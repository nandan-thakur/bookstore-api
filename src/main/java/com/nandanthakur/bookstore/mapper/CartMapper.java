package com.nandanthakur.bookstore.mapper;

import com.nandanthakur.bookstore.dto.cart.CartItemResponse;
import com.nandanthakur.bookstore.dto.cart.CartResponse;
import com.nandanthakur.bookstore.entity.Cart;
import com.nandanthakur.bookstore.entity.CartItem;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface CartMapper {

    CartResponse toResponse(Cart cart);

    @Mapping(target = "bookId", source = "book.id")
    @Mapping(target = "title", source = "book.title")
    @Mapping(target = "author", source = "book.author")
    @Mapping(target = "unitPrice", source = "book.price")
    CartItemResponse toItemResponse(CartItem item);
}
