package com.example.takeout.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.takeout.model.cart.CartItem;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CartItemMapper extends BaseMapper<CartItem> {
}
