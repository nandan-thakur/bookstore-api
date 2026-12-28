package com.nandanthakur.bookstore.entity;

import com.nandanthakur.bookstore.exception.InsufficientStockException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BookTest {

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t\n"})
    void rejectsMissingOrBlankTitle(String title) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Book(title, "Author", BigDecimal.ONE))
                .withMessageContaining("title");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t\n"})
    void rejectsMissingOrBlankAuthor(String author) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Book("Title", author, BigDecimal.ONE))
                .withMessageContaining("author");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"0.00", "-0.01"})
    void rejectsMissingOrNonPositivePrice(BigDecimal price) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new Book("Title", "Author", price))
                .withMessageContaining("price");
    }

    @Test
    void acceptsOneCent() {
        Book book = new Book("Title", "Author", new BigDecimal("0.01"));

        assertThat(book.getPrice()).isEqualByComparingTo("0.01");
    }

    @Test
    void rejectsNegativeInitialStock() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Book("Title", "Author", BigDecimal.ONE, -1));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void rejectsNonPositiveDeductionsWithoutChangingStock(int quantity) {
        Book book = new Book("Title", "Author", BigDecimal.ONE, 2);
        assertThatIllegalArgumentException().isThrownBy(() -> book.deductStock(quantity));
        assertThat(book.getAvailableQuantity()).isEqualTo(2);
    }

    @Test
    void cannotSellMoreCopiesAfterStockRunsOut() {
        Book book = new Book("Title", "Author", BigDecimal.ONE, 2);
        book.deductStock(2);
        assertThatThrownBy(() -> book.deductStock(1)).isInstanceOf(InsufficientStockException.class);
        assertThat(book.getAvailableQuantity()).isZero();
    }
}
