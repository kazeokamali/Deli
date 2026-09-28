package com.example.takeout.server.ordering.internal;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.takeout.model.order.OrderSubmission;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface OrderSubmissionMapper extends BaseMapper<OrderSubmission> {
}
