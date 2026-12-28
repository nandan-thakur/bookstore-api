package com.nandanthakur.bookstore.mapper;

import com.nandanthakur.bookstore.dto.order.OrderItemResponse;
import com.nandanthakur.bookstore.dto.order.OrderResponse;
import com.nandanthakur.bookstore.entity.CustomerOrder;
import com.nandanthakur.bookstore.entity.OrderItem;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface OrderMapper {

    OrderResponse toResponse(CustomerOrder order);

    OrderItemResponse toItemResponse(OrderItem item);
}
