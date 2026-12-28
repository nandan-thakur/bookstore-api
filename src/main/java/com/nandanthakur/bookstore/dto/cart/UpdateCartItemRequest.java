package com.nandanthakur.bookstore.dto.cart;

import com.nandanthakur.bookstore.entity.CartItem;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record UpdateCartItemRequest(
        @NotNull @Positive @Max(CartItem.MAX_QUANTITY) Integer quantity
) {
}
