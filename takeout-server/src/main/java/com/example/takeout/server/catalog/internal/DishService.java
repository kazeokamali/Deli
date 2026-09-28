package com.example.takeout.server.catalog.internal;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.takeout.common.BusinessException;
import com.example.takeout.common.ErrorCode;
import com.example.takeout.common.PageResponse;
import com.example.takeout.model.catalog.Category;
import com.example.takeout.model.catalog.CatalogDishResponse;
import com.example.takeout.model.catalog.Dish;
import com.example.takeout.model.catalog.DishCreateRequest;
import com.example.takeout.model.catalog.DishResponse;
import com.example.takeout.model.catalog.DishUpdateRequest;
import com.example.takeout.model.catalog.SetMeal;
import com.example.takeout.model.catalog.SetMealDish;
import com.example.takeout.server.catalog.internal.CategoryMapper;
import com.example.takeout.server.catalog.internal.DishMapper;
import com.example.takeout.server.catalog.internal.SetMealDishMapper;
import com.example.takeout.server.catalog.internal.SetMealMapper;
import java.time.LocalDateTime;
import java.util.Collections;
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
public class DishService {
    private final DishMapper dishMapper;
    private final CategoryMapper categoryMapper;
    private final CategoryService categoryService;
    private final SetMealDishMapper setMealDishMapper;
    private final SetMealMapper setMealMapper;

    public DishService(
            DishMapper dishMapper,
            CategoryMapper categoryMapper,
            CategoryService categoryService,
            SetMealDishMapper setMealDishMapper,
            SetMealMapper setMealMapper
    ) {
        this.dishMapper = dishMapper;
        this.categoryMapper = categoryMapper;
        this.categoryService = categoryService;
        this.setMealDishMapper = setMealDishMapper;
        this.setMealMapper = setMealMapper;
    }

    public PageResponse<DishResponse> findPage(
            long page,
            long size,
            Long categoryId,
            String name,
            Boolean enabled
    ) {
        LambdaQueryWrapper<Dish> query = Wrappers.<Dish>lambdaQuery()
                .eq(categoryId != null, Dish::getCategoryId, categoryId)
                .like(StringUtils.hasText(name), Dish::getName, normalized(name))
                .eq(enabled != null, Dish::getEnabled, enabled)
                .orderByDesc(Dish::getUpdatedAt)
                .orderByDesc(Dish::getId);
        IPage<Dish> result = dishMapper.selectPage(new Page<>(page, size), query);
        Map<Long, Category> categories = categoriesFor(result.getRecords());
        List<DishResponse> records = result.getRecords().stream()
                .map(dish -> toResponse(dish, categories.get(dish.getCategoryId())))
                .toList();
        return new PageResponse<>(
                result.getCurrent(),
                result.getSize(),
                result.getTotal(),
                result.getPages(),
                records
        );
    }

    public DishResponse findById(long id) {
        Dish dish = requireDish(id);
        return toResponse(dish, categoryMapper.selectById(dish.getCategoryId()));
    }

    public List<CatalogDishResponse> findPublic(long categoryId) {
        Category category;
        try {
            category = categoryService.requireDishCategory(categoryId, true);
        } catch (BusinessException exception) {
            if (exception.getErrorCode() == ErrorCode.NOT_FOUND
                    || exception.getErrorCode() == ErrorCode.BAD_REQUEST
                    || exception.getErrorCode() == ErrorCode.CONFLICT) {
                return List.of();
            }
            throw exception;
        }

        return dishMapper.selectList(Wrappers.<Dish>lambdaQuery()
                        .eq(Dish::getCategoryId, categoryId)
                        .eq(Dish::getEnabled, true)
                        .orderByAsc(Dish::getName)
                        .orderByAsc(Dish::getId))
                .stream()
                .map(this::toCatalogResponse)
                .toList();
    }

    @Transactional
    public DishResponse create(DishCreateRequest request) {
        Category category = categoryService.requireDishCategory(request.categoryId(), true);
        String name = normalized(request.name());
        ensureNameAvailable(name, null);

        LocalDateTime now = LocalDateTime.now();
        Dish dish = new Dish();
        dish.setCategoryId(category.getId());
        dish.setName(name);
        dish.setPrice(request.price());
        dish.setImageUrl(normalizedNullable(request.imageUrl()));
        dish.setDescription(normalizedNullable(request.description()));
        dish.setEnabled(true);
        dish.setCreatedAt(now);
        dish.setUpdatedAt(now);
        try {
            dishMapper.insert(dish);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(ErrorCode.CONFLICT, "dish name already exists");
        }
        return toResponse(requireDish(dish.getId()), category);
    }

    @Transactional
    public DishResponse update(long id, DishUpdateRequest request) {
        Dish dish = requireDish(id);
        if (!request.enabled()) {
            ensureNotUsedByEnabledSetMeal(id);
        }
        Category category = categoryService.requireDishCategory(
                request.categoryId(),
                request.enabled()
        );
        String name = normalized(request.name());
        ensureNameAvailable(name, id);

        dish.setCategoryId(category.getId());
        dish.setName(name);
        dish.setPrice(request.price());
        dish.setImageUrl(normalizedNullable(request.imageUrl()));
        dish.setDescription(normalizedNullable(request.description()));
        dish.setEnabled(request.enabled());
        dish.setUpdatedAt(LocalDateTime.now());
        try {
            dishMapper.updateById(dish);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(ErrorCode.CONFLICT, "dish name already exists");
        }
        return toResponse(requireDish(id), category);
    }

    @Transactional
    public DishResponse changeStatus(long id, boolean enabled) {
        Dish dish = requireDish(id);
        if (!enabled) {
            ensureNotUsedByEnabledSetMeal(id);
        }
        Category category = categoryService.requireDishCategory(dish.getCategoryId(), enabled);
        dish.setEnabled(enabled);
        dish.setUpdatedAt(LocalDateTime.now());
        dishMapper.updateById(dish);
        return toResponse(requireDish(id), category);
    }

    @Transactional
    public void delete(long id) {
        requireDish(id);
        if (setMealDishMapper.selectCount(Wrappers.<SetMealDish>lambdaQuery()
                .eq(SetMealDish::getDishId, id)) > 0) {
            throw new BusinessException(
                    ErrorCode.CONFLICT,
                    "dish cannot be deleted while it is used by set meals"
            );
        }
        dishMapper.deleteById(id);
    }

    private void ensureNotUsedByEnabledSetMeal(long dishId) {
        Set<Long> setMealIds = setMealDishMapper.selectList(Wrappers.<SetMealDish>lambdaQuery()
                        .eq(SetMealDish::getDishId, dishId))
                .stream()
                .map(SetMealDish::getSetMealId)
                .collect(Collectors.toSet());
        if (!setMealIds.isEmpty() && setMealMapper.selectCount(Wrappers.<SetMeal>lambdaQuery()
                .in(SetMeal::getId, setMealIds)
                .eq(SetMeal::getEnabled, true)) > 0) {
            throw new BusinessException(
                    ErrorCode.CONFLICT,
                    "dish cannot be disabled while it is used by enabled set meals"
            );
        }
    }

    private Dish requireDish(long id) {
        Dish dish = dishMapper.selectById(id);
        if (dish == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "dish not found");
        }
        return dish;
    }

    private void ensureNameAvailable(String name, Long excludedId) {
        LambdaQueryWrapper<Dish> query = Wrappers.<Dish>lambdaQuery()
                .eq(Dish::getName, name)
                .ne(excludedId != null, Dish::getId, excludedId);
        if (dishMapper.selectCount(query) > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "dish name already exists");
        }
    }

    private Map<Long, Category> categoriesFor(List<Dish> dishes) {
        if (dishes.isEmpty()) {
            return Collections.emptyMap();
        }
        Set<Long> categoryIds = dishes.stream().map(Dish::getCategoryId).collect(Collectors.toSet());
        return categoryMapper.selectByIds(categoryIds).stream()
                .collect(Collectors.toMap(Category::getId, Function.identity()));
    }

    private String normalized(String value) {
        return value == null ? null : value.trim();
    }

    private String normalizedNullable(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private DishResponse toResponse(Dish dish, Category category) {
        return new DishResponse(
                dish.getId(),
                dish.getCategoryId(),
                category == null ? null : category.getName(),
                dish.getName(),
                dish.getPrice(),
                dish.getImageUrl(),
                dish.getDescription(),
                dish.getEnabled(),
                dish.getCreatedAt(),
                dish.getUpdatedAt()
        );
    }

    private CatalogDishResponse toCatalogResponse(Dish dish) {
        return new CatalogDishResponse(
                dish.getId(),
                dish.getCategoryId(),
                dish.getName(),
                dish.getPrice(),
                dish.getImageUrl(),
                dish.getDescription()
        );
    }
}
