package com.nandanthakur.bookstore.dto.cart;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AddCartItemRequest(
        @NotNull @Positive Long bookId,
        @NotNull @Positive Integer quantity
) {
}
