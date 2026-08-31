package com.example.takeout.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.takeout.model.address.UserAddress;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserAddressMapper extends BaseMapper<UserAddress> {
}
