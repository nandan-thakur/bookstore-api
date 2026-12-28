package com.nandanthakur.bookstore.exception;

import lombok.Getter;

@Getter
public class InsufficientStockException extends RuntimeException {

    private final Long bookId;
    private final int availableQuantity;

    public InsufficientStockException(Long bookId, String title, int availableQuantity) {
        super("Insufficient stock for " + title + ". Available copies: " + availableQuantity + ".");
        this.bookId = bookId;
        this.availableQuantity = availableQuantity;
    }
}
