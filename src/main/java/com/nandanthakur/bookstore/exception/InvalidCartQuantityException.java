package com.nandanthakur.bookstore.exception;

public class InvalidCartQuantityException extends RuntimeException {

    public InvalidCartQuantityException() {
        super("Cart item quantity exceeds the supported limit.");
    }
}
