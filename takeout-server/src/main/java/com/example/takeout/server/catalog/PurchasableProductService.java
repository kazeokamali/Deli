package com.example.takeout.server.catalog;

import com.example.takeout.common.BusinessException;
import com.example.takeout.common.ErrorCode;
import com.example.takeout.model.cart.CartItemType;
import com.example.takeout.model.catalog.Category;
import com.example.takeout.model.catalog.Dish;
import com.example.takeout.model.catalog.SetMeal;
import com.example.takeout.server.catalog.internal.CategoryMapper;
import com.example.takeout.server.catalog.internal.DishMapper;
import com.example.takeout.server.catalog.internal.SetMealMapper;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class PurchasableProductService {
    private final DishMapper dishMapper;
    private final SetMealMapper setMealMapper;
    private final CategoryMapper categoryMapper;

    public PurchasableProductService(
            DishMapper dishMapper,
            SetMealMapper setMealMapper,
            CategoryMapper categoryMapper
    ) {
        this.dishMapper = dishMapper;
        this.setMealMapper = setMealMapper;
        this.categoryMapper = categoryMapper;
    }

    public ProductSnapshot requireAvailable(CartItemType type, long itemId) {
        ProductKey key = new ProductKey(type, itemId);
        return requireAvailable(List.of(key)).get(key);
    }

    public Map<ProductKey, ProductSnapshot> requireAvailable(List<ProductKey> keys) {
        Set<Long> dishIds = idsOfType(keys, CartItemType.DISH);
        Set<Long> setMealIds = idsOfType(keys, CartItemType.SET_MEAL);
        Map<Long, Dish> dishes = dishIds.isEmpty()
                ? Map.of()
                : dishMapper.selectByIds(dishIds).stream()
                        .collect(Collectors.toMap(Dish::getId, Function.identity()));
        Map<Long, SetMeal> setMeals = setMealIds.isEmpty()
                ? Map.of()
                : setMealMapper.selectByIds(setMealIds).stream()
                        .collect(Collectors.toMap(SetMeal::getId, Function.identity()));
        Set<Long> categoryIds = java.util.stream.Stream.concat(
                        dishes.values().stream().map(Dish::getCategoryId),
                        setMeals.values().stream().map(SetMeal::getCategoryId)
                )
                .collect(Collectors.toSet());
        Map<Long, Category> categories = categoryIds.isEmpty()
                ? Map.of()
                : categoryMapper.selectByIds(categoryIds).stream()
                        .collect(Collectors.toMap(Category::getId, Function.identity()));

        Map<ProductKey, ProductSnapshot> result = new LinkedHashMap<>();
        for (ProductKey key : keys) {
            result.put(key, switch (key.type()) {
                case DISH -> snapshotOf(requireAvailableDish(
                        dishes.get(key.itemId()),
                        categories
                ));
                case SET_MEAL -> snapshotOf(requireAvailableSetMeal(
                        setMeals.get(key.itemId()),
                        categories
                ));
            });
        }
        return result;
    }

    private Set<Long> idsOfType(List<ProductKey> keys, CartItemType type) {
        return keys.stream()
                .filter(key -> key.type() == type)
                .map(ProductKey::itemId)
                .collect(Collectors.toSet());
    }

    private Dish requireAvailableDish(Dish dish, Map<Long, Category> categories) {
        if (dish == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "dish not found");
        }
        requireEnabledCategory(categories.get(dish.getCategoryId()));
        if (!Boolean.TRUE.equals(dish.getEnabled())) {
            throw new BusinessException(ErrorCode.CONFLICT, "dish is unavailable");
        }
        return dish;
    }

    private SetMeal requireAvailableSetMeal(
            SetMeal setMeal,
            Map<Long, Category> categories
    ) {
        if (setMeal == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "set meal not found");
        }
        requireEnabledCategory(categories.get(setMeal.getCategoryId()));
        if (!Boolean.TRUE.equals(setMeal.getEnabled())) {
            throw new BusinessException(ErrorCode.CONFLICT, "set meal is unavailable");
        }
        return setMeal;
    }

    private void requireEnabledCategory(Category category) {
        if (category == null || !Boolean.TRUE.equals(category.getEnabled())) {
            throw new BusinessException(ErrorCode.CONFLICT, "product category is unavailable");
        }
    }

    private ProductSnapshot snapshotOf(Dish dish) {
        return new ProductSnapshot(dish.getName(), dish.getPrice(), dish.getImageUrl());
    }

    private ProductSnapshot snapshotOf(SetMeal setMeal) {
        return new ProductSnapshot(setMeal.getName(), setMeal.getPrice(), setMeal.getImageUrl());
    }

    public record ProductKey(CartItemType type, Long itemId) {
    }

    public record ProductSnapshot(String name, BigDecimal price, String imageUrl) {
    }
}
