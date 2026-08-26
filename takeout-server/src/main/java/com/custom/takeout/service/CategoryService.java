package com.custom.takeout.service;

import com.custom.takeout.model.dto.CategoryCreateDTO;
import com.custom.takeout.model.vo.CategoryVO;

public interface CategoryService {

    CategoryVO create(CategoryCreateDTO categoryCreateDTO);
}