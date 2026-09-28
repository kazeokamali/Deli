package com.example.takeout.server.catalog.internal;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.takeout.model.catalog.Category;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CategoryMapper extends BaseMapper<Category> {
}
