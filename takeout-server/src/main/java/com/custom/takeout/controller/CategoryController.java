package com.custom.takeout.controller;

import com.custom.takeout.common.result.Result;
import com.custom.takeout.model.dto.CategoryCreateDTO;
import com.custom.takeout.model.vo.CategoryVO;
import com.custom.takeout.service.CategoryService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;


@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Result<CategoryVO> create(@Valid @RequestBody CategoryCreateDTO categoryCreateDTO) {
        CategoryVO category = categoryService.create(categoryCreateDTO);
        return Result.success(category);
    }
}