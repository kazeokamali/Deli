package com.example.takeout.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.takeout.model.user.AppUser;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AppUserMapper extends BaseMapper<AppUser> {
}
