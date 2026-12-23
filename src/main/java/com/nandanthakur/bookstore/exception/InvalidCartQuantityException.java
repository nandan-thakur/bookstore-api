package com.nandanthakur.bookstore.exception;

import com.nandanthakur.bookstore.service.CartService;

public class InvalidCartQuantityException extends RuntimeException {

    public InvalidCartQuantityException() {
        super("Cart item quantity cannot exceed " + CartService.MAX_ITEM_QUANTITY + " per book.");
    }
}
