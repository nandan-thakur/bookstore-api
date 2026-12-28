package com.nandanthakur.bookstore.entity;

import com.nandanthakur.bookstore.exception.InvalidCartQuantityException;

enum QuantityChange {
    ADD {
        @Override
        int apply(int current, int requested) {
            if (requested < 1 || requested > CartItem.MAX_QUANTITY - current) {
                throw new InvalidCartQuantityException();
            }
            return current + requested;
        }
    },
    SET {
        @Override
        int apply(int current, int requested) {
            if (!CartItem.isValidQuantity(requested)) {
                throw new InvalidCartQuantityException();
            }
            return requested;
        }
    };

    abstract int apply(int current, int requested);
}
