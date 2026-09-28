package com.example.takeout.server.catalog.internal;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.takeout.common.BusinessException;
import com.example.takeout.common.ErrorCode;
import com.example.takeout.common.PageResponse;
import com.example.takeout.model.catalog.CatalogSetMealResponse;
import com.example.takeout.model.catalog.Category;
import com.example.takeout.model.catalog.Dish;
import com.example.takeout.model.catalog.SetMeal;
import com.example.takeout.model.catalog.SetMealCreateRequest;
import com.example.takeout.model.catalog.SetMealDish;
import com.example.takeout.model.catalog.SetMealDishItemRequest;
import com.example.takeout.model.catalog.SetMealDishItemResponse;
import com.example.takeout.model.catalog.SetMealResponse;
import com.example.takeout.model.catalog.SetMealUpdateRequest;
import com.example.takeout.server.catalog.internal.CategoryMapper;
import com.example.takeout.server.catalog.internal.DishMapper;
import com.example.takeout.server.catalog.internal.SetMealDishMapper;
import com.example.takeout.server.catalog.internal.SetMealMapper;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Transactional(readOnly = true)
public class SetMealService {
    private final SetMealMapper setMealMapper;
    private final SetMealDishMapper setMealDishMapper;
    private final CategoryMapper categoryMapper;
    private final DishMapper dishMapper;
    private final CategoryService categoryService;

    public SetMealService(
            SetMealMapper setMealMapper,
            SetMealDishMapper setMealDishMapper,
            CategoryMapper categoryMapper,
            DishMapper dishMapper,
            CategoryService categoryService
    ) {
        this.setMealMapper = setMealMapper;
        this.setMealDishMapper = setMealDishMapper;
        this.categoryMapper = categoryMapper;
        this.dishMapper = dishMapper;
        this.categoryService = categoryService;
    }

    public PageResponse<SetMealResponse> findPage(
            long page,
            long size,
            Long categoryId,
            String name,
            Boolean enabled
    ) {
        LambdaQueryWrapper<SetMeal> query = Wrappers.<SetMeal>lambdaQuery()
                .eq(categoryId != null, SetMeal::getCategoryId, categoryId)
                .like(StringUtils.hasText(name), SetMeal::getName, normalized(name))
                .eq(enabled != null, SetMeal::getEnabled, enabled)
                .orderByDesc(SetMeal::getUpdatedAt)
                .orderByDesc(SetMeal::getId);
        IPage<SetMeal> result = setMealMapper.selectPage(new Page<>(page, size), query);
        List<SetMealResponse> records = toResponses(result.getRecords());
        return new PageResponse<>(
                result.getCurrent(),
                result.getSize(),
                result.getTotal(),
                result.getPages(),
                records
        );
    }

    public SetMealResponse findById(long id) {
        return toResponses(List.of(requireSetMeal(id))).getFirst();
    }

    public List<CatalogSetMealResponse> findPublic(long categoryId) {
        try {
            categoryService.requireSetMealCategory(categoryId, true);
        } catch (BusinessException exception) {
            if (exception.getErrorCode() == ErrorCode.NOT_FOUND
                    || exception.getErrorCode() == ErrorCode.BAD_REQUEST
                    || exception.getErrorCode() == ErrorCode.CONFLICT) {
                return List.of();
            }
            throw exception;
        }

        List<SetMeal> setMeals = setMealMapper.selectList(Wrappers.<SetMeal>lambdaQuery()
                .eq(SetMeal::getCategoryId, categoryId)
                .eq(SetMeal::getEnabled, true)
                .orderByAsc(SetMeal::getName)
                .orderByAsc(SetMeal::getId));
        Map<Long, List<SetMealDishItemResponse>> items = loadItems(idsOf(setMeals));
        return setMeals.stream()
                .map(setMeal -> new CatalogSetMealResponse(
                        setMeal.getId(),
                        setMeal.getCategoryId(),
                        setMeal.getName(),
                        setMeal.getPrice(),
                        setMeal.getImageUrl(),
                        setMeal.getDescription(),
                        items.getOrDefault(setMeal.getId(), List.of())
                ))
                .toList();
    }

    @Transactional
    public SetMealResponse create(SetMealCreateRequest request) {
        Category category = categoryService.requireSetMealCategory(request.categoryId(), true);
        Map<Long, Dish> dishes = validateDishItems(request.dishes(), true);
        String name = normalized(request.name());
        ensureNameAvailable(name, null);

        LocalDateTime now = LocalDateTime.now();
        SetMeal setMeal = new SetMeal();
        setMeal.setCategoryId(category.getId());
        setMeal.setName(name);
        setMeal.setPrice(request.price());
        setMeal.setImageUrl(normalizedNullable(request.imageUrl()));
        setMeal.setDescription(normalizedNullable(request.description()));
        setMeal.setEnabled(true);
        setMeal.setCreatedAt(now);
        setMeal.setUpdatedAt(now);
        try {
            setMealMapper.insert(setMeal);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(ErrorCode.CONFLICT, "set meal name already exists");
        }
        replaceDishItems(setMeal.getId(), request.dishes(), dishes);
        return findById(setMeal.getId());
    }

    @Transactional
    public SetMealResponse update(long id, SetMealUpdateRequest request) {
        SetMeal setMeal = requireSetMeal(id);
        Category category = categoryService.requireSetMealCategory(
                request.categoryId(),
                request.enabled()
        );
        Map<Long, Dish> dishes = validateDishItems(request.dishes(), request.enabled());
        String name = normalized(request.name());
        ensureNameAvailable(name, id);

        setMeal.setCategoryId(category.getId());
        setMeal.setName(name);
        setMeal.setPrice(request.price());
        setMeal.setImageUrl(normalizedNullable(request.imageUrl()));
        setMeal.setDescription(normalizedNullable(request.description()));
        setMeal.setEnabled(request.enabled());
        setMeal.setUpdatedAt(LocalDateTime.now());
        try {
            setMealMapper.updateById(setMeal);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(ErrorCode.CONFLICT, "set meal name already exists");
        }
        replaceDishItems(id, request.dishes(), dishes);
        return findById(id);
    }

    @Transactional
    public SetMealResponse changeStatus(long id, boolean enabled) {
        SetMeal setMeal = requireSetMeal(id);
        if (enabled) {
            categoryService.requireSetMealCategory(setMeal.getCategoryId(), true);
            List<SetMealDish> relations = relationsFor(id);
            if (relations.isEmpty()) {
                throw new BusinessException(
                        ErrorCode.CONFLICT,
                        "set meal must contain at least one dish"
                );
            }
            validateDishItems(relations.stream()
                    .map(item -> new SetMealDishItemRequest(item.getDishId(), item.getQuantity()))
                    .toList(), true);
        }
        setMeal.setEnabled(enabled);
        setMeal.setUpdatedAt(LocalDateTime.now());
        setMealMapper.updateById(setMeal);
        return findById(id);
    }

    @Transactional
    public void delete(long id) {
        requireSetMeal(id);
        setMealDishMapper.delete(Wrappers.<SetMealDish>lambdaQuery()
                .eq(SetMealDish::getSetMealId, id));
        setMealMapper.deleteById(id);
    }

    private SetMeal requireSetMeal(long id) {
        SetMeal setMeal = setMealMapper.selectById(id);
        if (setMeal == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "set meal not found");
        }
        return setMeal;
    }

    private void ensureNameAvailable(String name, Long excludedId) {
        LambdaQueryWrapper<SetMeal> query = Wrappers.<SetMeal>lambdaQuery()
                .eq(SetMeal::getName, name)
                .ne(excludedId != null, SetMeal::getId, excludedId);
        if (setMealMapper.selectCount(query) > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "set meal name already exists");
        }
    }

    private Map<Long, Dish> validateDishItems(
            List<SetMealDishItemRequest> items,
            boolean mustBeEnabled
    ) {
        if (items == null || items.isEmpty()) {
            throw new BusinessException(
                    ErrorCode.BAD_REQUEST,
                    "set meal must contain at least one dish"
            );
        }
        Set<Long> dishIds = items.stream()
                .map(SetMealDishItemRequest::dishId)
                .collect(Collectors.toSet());
        if (dishIds.size() != items.size()) {
            throw new BusinessException(
                    ErrorCode.BAD_REQUEST,
                    "set meal cannot contain duplicate dishes"
            );
        }

        Map<Long, Dish> dishes = dishMapper.selectByIds(dishIds).stream()
                .collect(Collectors.toMap(Dish::getId, Function.identity()));
        if (dishes.size() != dishIds.size()) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "one or more dishes were not found");
        }
        if (mustBeEnabled && dishes.values().stream()
                .anyMatch(dish -> !Boolean.TRUE.equals(dish.getEnabled()))) {
            throw new BusinessException(
                    ErrorCode.CONFLICT,
                    "enabled set meal can only contain enabled dishes"
            );
        }
        return dishes;
    }

    private void replaceDishItems(
            long setMealId,
            List<SetMealDishItemRequest> items,
            Map<Long, Dish> dishes
    ) {
        setMealDishMapper.delete(Wrappers.<SetMealDish>lambdaQuery()
                .eq(SetMealDish::getSetMealId, setMealId));
        for (SetMealDishItemRequest item : items) {
            SetMealDish relation = new SetMealDish();
            relation.setSetMealId(setMealId);
            relation.setDishId(dishes.get(item.dishId()).getId());
            relation.setQuantity(item.quantity());
            setMealDishMapper.insert(relation);
        }
    }

    private List<SetMealResponse> toResponses(List<SetMeal> setMeals) {
        if (setMeals.isEmpty()) {
            return List.of();
        }
        Set<Long> categoryIds = setMeals.stream()
                .map(SetMeal::getCategoryId)
                .collect(Collectors.toSet());
        Map<Long, Category> categories = categoryMapper.selectByIds(categoryIds).stream()
                .collect(Collectors.toMap(Category::getId, Function.identity()));
        Map<Long, List<SetMealDishItemResponse>> items = loadItems(idsOf(setMeals));
        return setMeals.stream()
                .map(setMeal -> {
                    Category category = categories.get(setMeal.getCategoryId());
                    return new SetMealResponse(
                            setMeal.getId(),
                            setMeal.getCategoryId(),
                            category == null ? null : category.getName(),
                            setMeal.getName(),
                            setMeal.getPrice(),
                            setMeal.getImageUrl(),
                            setMeal.getDescription(),
                            setMeal.getEnabled(),
                            items.getOrDefault(setMeal.getId(), List.of()),
                            setMeal.getCreatedAt(),
                            setMeal.getUpdatedAt()
                    );
                })
                .toList();
    }

    private Map<Long, List<SetMealDishItemResponse>> loadItems(Set<Long> setMealIds) {
        if (setMealIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<SetMealDish> relations = setMealDishMapper.selectList(
                Wrappers.<SetMealDish>lambdaQuery()
                        .in(SetMealDish::getSetMealId, setMealIds)
                        .orderByAsc(SetMealDish::getId)
        );
        if (relations.isEmpty()) {
            return Collections.emptyMap();
        }
        Set<Long> dishIds = relations.stream()
                .map(SetMealDish::getDishId)
                .collect(Collectors.toSet());
        Map<Long, Dish> dishes = dishMapper.selectByIds(dishIds).stream()
                .collect(Collectors.toMap(Dish::getId, Function.identity()));
        Map<Long, List<SetMealDishItemResponse>> result = new LinkedHashMap<>();
        for (SetMealDish relation : relations) {
            Dish dish = dishes.get(relation.getDishId());
            if (dish == null) {
                continue;
            }
            result.computeIfAbsent(relation.getSetMealId(), ignored -> new java.util.ArrayList<>())
                    .add(new SetMealDishItemResponse(
                            dish.getId(),
                            dish.getName(),
                            dish.getPrice(),
                            relation.getQuantity()
                    ));
        }
        return result;
    }

    private List<SetMealDish> relationsFor(long setMealId) {
        return setMealDishMapper.selectList(Wrappers.<SetMealDish>lambdaQuery()
                .eq(SetMealDish::getSetMealId, setMealId)
                .orderByAsc(SetMealDish::getId));
    }

    private Set<Long> idsOf(List<SetMeal> setMeals) {
        return setMeals.stream().map(SetMeal::getId).collect(Collectors.toSet());
    }

    private String normalized(String value) {
        return value == null ? null : value.trim();
    }

    private String normalizedNullable(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
