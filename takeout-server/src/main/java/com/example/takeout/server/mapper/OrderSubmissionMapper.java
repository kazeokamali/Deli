package com.example.takeout.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.takeout.model.order.OrderSubmission;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface OrderSubmissionMapper extends BaseMapper<OrderSubmission> {
}
