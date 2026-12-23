package com.nandanthakur.bookstore.dto.order;

import java.math.BigDecimal;

public record OrderItemResponse(Long bookId, String title, String author, BigDecimal unitPrice,
                                int quantity, BigDecimal subtotal) {
}
