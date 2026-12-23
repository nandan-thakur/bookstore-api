package com.nandanthakur.bookstore.dto.book;

import java.util.List;

public record BookPageResponse(
        List<BookResponse> items,
        int page,
        int size,
        long totalItems,
        int totalPages,
        boolean hasNext,
        boolean hasPrevious
) {
}
