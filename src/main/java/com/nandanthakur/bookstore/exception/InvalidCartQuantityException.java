package com.nandanthakur.bookstore.exception;

import com.nandanthakur.bookstore.entity.CartItem;

public class InvalidCartQuantityException extends RuntimeException {

    public InvalidCartQuantityException() {
        super("Cart item quantity must be between 1 and " + CartItem.MAX_QUANTITY + " per book.");
    }
}
