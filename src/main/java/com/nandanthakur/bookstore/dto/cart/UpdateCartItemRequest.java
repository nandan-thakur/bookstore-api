package com.nandanthakur.bookstore.dto.cart;

import com.nandanthakur.bookstore.service.CartService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record UpdateCartItemRequest(
        @NotNull @Positive @Max(CartService.MAX_ITEM_QUANTITY) Integer quantity
) {
}
