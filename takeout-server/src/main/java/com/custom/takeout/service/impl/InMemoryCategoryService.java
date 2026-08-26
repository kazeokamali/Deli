package com.custom.takeout.service.impl;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import com.custom.takeout.model.dto.CategoryCreateDTO;
import com.custom.takeout.model.vo.CategoryVO;
import com.custom.takeout.service.CategoryService;
import org.springframework.stereotype.Service;

@Service
public class InMemoryCategoryService implements CategoryService {

    private final AtomicLong idGenerator = new AtomicLong();
    private final Map<Long, CategoryVO> categories = new ConcurrentHashMap<>();

    @Override
    public CategoryVO create(CategoryCreateDTO categoryCreateDTO) {
        long id = idGenerator.incrementAndGet();
        CategoryVO category = new CategoryVO(
                id,
                categoryCreateDTO.name(),
                categoryCreateDTO.sort(),
                1
        );
        categories.put(id, category);
        return category;
    }
}