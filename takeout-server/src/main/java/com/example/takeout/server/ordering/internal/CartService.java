package com.example.takeout.server.ordering.internal;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.takeout.common.BusinessException;
import com.example.takeout.common.ErrorCode;
import com.example.takeout.model.cart.CartItem;
import com.example.takeout.model.cart.CartItemAddRequest;
import com.example.takeout.model.cart.CartItemResponse;
import com.example.takeout.model.cart.CartItemUpdateRequest;
import com.example.takeout.model.cart.CartResponse;
import com.example.takeout.server.catalog.PurchasableProductService;
import com.example.takeout.server.catalog.PurchasableProductService.ProductSnapshot;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CartService {
    private static final int MAX_DISTINCT_ITEMS = 50;
    private static final int MAX_ITEM_QUANTITY = 99;

    private final CartItemMapper cartItemMapper;
    private final PurchasableProductService purchasableProductService;

    public CartService(
            CartItemMapper cartItemMapper,
            PurchasableProductService purchasableProductService
    ) {
        this.cartItemMapper = cartItemMapper;
        this.purchasableProductService = purchasableProductService;
    }

    public CartResponse findCart(long userId) {
        return toCartResponse(itemsFor(userId));
    }

    @Transactional
    public CartResponse addItem(long userId, CartItemAddRequest request) {
        ProductSnapshot product = purchasableProductService.requireAvailable(
                request.itemType(),
                request.itemId()
        );
        CartItem existing = cartItemMapper.selectOne(Wrappers.<CartItem>lambdaQuery()
                .eq(CartItem::getUserId, userId)
                .eq(CartItem::getItemType, request.itemType())
                .eq(CartItem::getItemId, request.itemId()));
        LocalDateTime now = LocalDateTime.now();
        if (existing != null) {
            int quantity = existing.getQuantity() + request.quantity();
            if (quantity > MAX_ITEM_QUANTITY) {
                throw new BusinessException(ErrorCode.CONFLICT, "cart item quantity limit reached");
            }
            applyProduct(existing, product);
            existing.setQuantity(quantity);
            existing.setSelected(true);
            existing.setUpdatedAt(now);
            cartItemMapper.updateById(existing);
            return findCart(userId);
        }

        if (cartItemMapper.selectCount(Wrappers.<CartItem>lambdaQuery()
                .eq(CartItem::getUserId, userId)) >= MAX_DISTINCT_ITEMS) {
            throw new BusinessException(ErrorCode.CONFLICT, "cart item limit reached");
        }
        CartItem item = new CartItem();
        item.setUserId(userId);
        item.setItemType(request.itemType());
        item.setItemId(request.itemId());
        applyProduct(item, product);
        item.setQuantity(request.quantity());
        item.setSelected(true);
        item.setCreatedAt(now);
        item.setUpdatedAt(now);
        try {
            cartItemMapper.insert(item);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(ErrorCode.CONFLICT, "cart item was updated concurrently");
        }
        return findCart(userId);
    }

    @Transactional
    public CartResponse updateItem(long userId, long id, CartItemUpdateRequest request) {
        CartItem item = requireOwnedItem(userId, id);
        item.setQuantity(request.quantity());
        item.setSelected(request.selected());
        item.setUpdatedAt(LocalDateTime.now());
        cartItemMapper.updateById(item);
        return findCart(userId);
    }

    @Transactional
    public CartResponse updateSelection(long userId, boolean selected) {
        cartItemMapper.update(
                null,
                Wrappers.<CartItem>lambdaUpdate()
                        .eq(CartItem::getUserId, userId)
                        .set(CartItem::getSelected, selected)
                        .set(CartItem::getUpdatedAt, LocalDateTime.now())
        );
        return findCart(userId);
    }

    @Transactional
    public CartResponse deleteItem(long userId, long id) {
        requireOwnedItem(userId, id);
        cartItemMapper.delete(Wrappers.<CartItem>lambdaQuery()
                .eq(CartItem::getId, id)
                .eq(CartItem::getUserId, userId));
        return findCart(userId);
    }

    @Transactional
    public void clear(long userId) {
        cartItemMapper.delete(Wrappers.<CartItem>lambdaQuery()
                .eq(CartItem::getUserId, userId));
    }

    private List<CartItem> itemsFor(long userId) {
        return cartItemMapper.selectList(Wrappers.<CartItem>lambdaQuery()
                .eq(CartItem::getUserId, userId)
                .orderByDesc(CartItem::getUpdatedAt)
                .orderByDesc(CartItem::getId));
    }

    private CartItem requireOwnedItem(long userId, long id) {
        CartItem item = cartItemMapper.selectOne(Wrappers.<CartItem>lambdaQuery()
                .eq(CartItem::getId, id)
                .eq(CartItem::getUserId, userId));
        if (item == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "cart item not found");
        }
        return item;
    }

    private void applyProduct(CartItem item, ProductSnapshot product) {
        item.setItemName(product.name());
        item.setUnitPrice(product.price());
        item.setImageUrl(product.imageUrl());
    }

    private CartResponse toCartResponse(List<CartItem> items) {
        List<CartItemResponse> responses = items.stream().map(this::toResponse).toList();
        int totalQuantity = items.stream().mapToInt(CartItem::getQuantity).sum();
        int selectedQuantity = items.stream()
                .filter(item -> Boolean.TRUE.equals(item.getSelected()))
                .mapToInt(CartItem::getQuantity)
                .sum();
        BigDecimal selectedAmount = responses.stream()
                .filter(item -> Boolean.TRUE.equals(item.selected()))
                .map(CartItemResponse::lineAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CartResponse(responses, totalQuantity, selectedQuantity, selectedAmount);
    }

    private CartItemResponse toResponse(CartItem item) {
        BigDecimal lineAmount = item.getUnitPrice()
                .multiply(BigDecimal.valueOf(item.getQuantity()));
        return new CartItemResponse(
                item.getId(),
                item.getItemType(),
                item.getItemId(),
                item.getItemName(),
                item.getUnitPrice(),
                item.getImageUrl(),
                item.getQuantity(),
                item.getSelected(),
                lineAmount
        );
    }
}
