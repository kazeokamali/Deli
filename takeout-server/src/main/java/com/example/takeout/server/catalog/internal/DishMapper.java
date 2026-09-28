package com.example.takeout.server.catalog.internal;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.takeout.model.catalog.Dish;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface DishMapper extends BaseMapper<Dish> {
}
