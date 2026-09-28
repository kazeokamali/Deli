package com.example.takeout.server.catalog.internal;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.takeout.common.BusinessException;
import com.example.takeout.common.ErrorCode;
import com.example.takeout.model.catalog.Category;
import com.example.takeout.model.catalog.CategoryCreateRequest;
import com.example.takeout.model.catalog.CategoryResponse;
import com.example.takeout.model.catalog.CategoryType;
import com.example.takeout.model.catalog.CategoryUpdateRequest;
import com.example.takeout.model.catalog.CatalogCategoryResponse;
import com.example.takeout.model.catalog.Dish;
import com.example.takeout.model.catalog.SetMeal;
import com.example.takeout.server.catalog.internal.CategoryMapper;
import com.example.takeout.server.catalog.internal.DishMapper;
import com.example.takeout.server.catalog.internal.SetMealMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Transactional(readOnly = true)
public class CategoryService {
    private final CategoryMapper categoryMapper;
    private final DishMapper dishMapper;
    private final SetMealMapper setMealMapper;

    public CategoryService(
            CategoryMapper categoryMapper,
            DishMapper dishMapper,
            SetMealMapper setMealMapper
    ) {
        this.categoryMapper = categoryMapper;
        this.dishMapper = dishMapper;
        this.setMealMapper = setMealMapper;
    }

    public List<CategoryResponse> findAll(CategoryType type, Boolean enabled, String name) {
        LambdaQueryWrapper<Category> query = Wrappers.<Category>lambdaQuery()
                .eq(type != null, Category::getType, type)
                .eq(enabled != null, Category::getEnabled, enabled)
                .like(StringUtils.hasText(name), Category::getName, normalized(name))
                .orderByAsc(Category::getSortOrder)
                .orderByAsc(Category::getId);
        return categoryMapper.selectList(query).stream().map(this::toResponse).toList();
    }

    public List<CatalogCategoryResponse> findPublic(CategoryType type) {
        return categoryMapper.selectList(Wrappers.<Category>lambdaQuery()
                        .eq(Category::getEnabled, true)
                        .eq(type != null, Category::getType, type)
                        .orderByAsc(Category::getSortOrder)
                        .orderByAsc(Category::getId))
                .stream()
                .map(this::toCatalogResponse)
                .toList();
    }

    public CategoryResponse findById(long id) {
        return toResponse(requireCategory(id));
    }

    @Transactional
    public CategoryResponse create(CategoryCreateRequest request) {
        String name = normalized(request.name());
        ensureNameAvailable(name, request.type(), null);

        LocalDateTime now = LocalDateTime.now();
        Category category = new Category();
        category.setName(name);
        category.setType(request.type());
        category.setSortOrder(request.sortOrder());
        category.setEnabled(true);
        category.setCreatedAt(now);
        category.setUpdatedAt(now);
        try {
            categoryMapper.insert(category);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(ErrorCode.CONFLICT, "category name already exists");
        }
        return toResponse(requireCategory(category.getId()));
    }

    @Transactional
    public CategoryResponse update(long id, CategoryUpdateRequest request) {
        Category category = requireCategory(id);
        String name = normalized(request.name());
        ensureNameAvailable(name, request.type(), id);
        validateCategoryTransition(category, request.type(), request.enabled());

        category.setName(name);
        category.setType(request.type());
        category.setSortOrder(request.sortOrder());
        category.setEnabled(request.enabled());
        category.setUpdatedAt(LocalDateTime.now());
        try {
            categoryMapper.updateById(category);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(ErrorCode.CONFLICT, "category name already exists");
        }
        return toResponse(requireCategory(id));
    }

    @Transactional
    public CategoryResponse changeStatus(long id, boolean enabled) {
        Category category = requireCategory(id);
        validateCategoryTransition(category, category.getType(), enabled);
        category.setEnabled(enabled);
        category.setUpdatedAt(LocalDateTime.now());
        categoryMapper.updateById(category);
        return toResponse(requireCategory(id));
    }

    @Transactional
    public void delete(long id) {
        requireCategory(id);
        if (countDishes(id, null) > 0) {
            throw new BusinessException(
                    ErrorCode.CONFLICT,
                    "category cannot be deleted while it contains dishes"
            );
        }
        if (countSetMeals(id, null) > 0) {
            throw new BusinessException(
                    ErrorCode.CONFLICT,
                    "category cannot be deleted while it contains set meals"
            );
        }
        categoryMapper.deleteById(id);
    }

    Category requireDishCategory(long id, boolean mustBeEnabled) {
        Category category = requireCategory(id);
        if (category.getType() != CategoryType.DISH) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "category type must be DISH");
        }
        if (mustBeEnabled && !Boolean.TRUE.equals(category.getEnabled())) {
            throw new BusinessException(ErrorCode.CONFLICT, "category is disabled");
        }
        return category;
    }

    Category requireSetMealCategory(long id, boolean mustBeEnabled) {
        Category category = requireCategory(id);
        if (category.getType() != CategoryType.SET_MEAL) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "category type must be SET_MEAL");
        }
        if (mustBeEnabled && !Boolean.TRUE.equals(category.getEnabled())) {
            throw new BusinessException(ErrorCode.CONFLICT, "category is disabled");
        }
        return category;
    }

    private Category requireCategory(long id) {
        Category category = categoryMapper.selectById(id);
        if (category == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "category not found");
        }
        return category;
    }

    private void ensureNameAvailable(String name, CategoryType type, Long excludedId) {
        LambdaQueryWrapper<Category> query = Wrappers.<Category>lambdaQuery()
                .eq(Category::getName, name)
                .eq(Category::getType, type)
                .ne(excludedId != null, Category::getId, excludedId);
        if (categoryMapper.selectCount(query) > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "category name already exists");
        }
    }

    private void validateCategoryTransition(
            Category category,
            CategoryType targetType,
            boolean targetEnabled
    ) {
        if (category.getType() == CategoryType.DISH
                && targetType != CategoryType.DISH
                && countDishes(category.getId(), null) > 0) {
            throw new BusinessException(
                    ErrorCode.CONFLICT,
                    "category type cannot change while it contains dishes"
            );
        }
        if (Boolean.TRUE.equals(category.getEnabled())
                && !targetEnabled
                && countDishes(category.getId(), true) > 0) {
            throw new BusinessException(
                    ErrorCode.CONFLICT,
                    "category cannot be disabled while it contains enabled dishes"
            );
        }
        if (category.getType() == CategoryType.SET_MEAL
                && targetType != CategoryType.SET_MEAL
                && countSetMeals(category.getId(), null) > 0) {
            throw new BusinessException(
                    ErrorCode.CONFLICT,
                    "category type cannot change while it contains set meals"
            );
        }
        if (Boolean.TRUE.equals(category.getEnabled())
                && !targetEnabled
                && countSetMeals(category.getId(), true) > 0) {
            throw new BusinessException(
                    ErrorCode.CONFLICT,
                    "category cannot be disabled while it contains enabled set meals"
            );
        }
    }

    private long countDishes(long categoryId, Boolean enabled) {
        return dishMapper.selectCount(Wrappers.<Dish>lambdaQuery()
                .eq(Dish::getCategoryId, categoryId)
                .eq(enabled != null, Dish::getEnabled, enabled));
    }

    private long countSetMeals(long categoryId, Boolean enabled) {
        return setMealMapper.selectCount(Wrappers.<SetMeal>lambdaQuery()
                .eq(SetMeal::getCategoryId, categoryId)
                .eq(enabled != null, SetMeal::getEnabled, enabled));
    }

    private String normalized(String value) {
        return value == null ? null : value.trim();
    }

    private CategoryResponse toResponse(Category category) {
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getType(),
                category.getSortOrder(),
                category.getEnabled(),
                category.getCreatedAt(),
                category.getUpdatedAt()
        );
    }

    private CatalogCategoryResponse toCatalogResponse(Category category) {
        return new CatalogCategoryResponse(
                category.getId(),
                category.getName(),
                category.getType(),
                category.getSortOrder()
        );
    }
}
