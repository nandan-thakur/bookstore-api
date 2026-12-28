package com.nandanthakur.bookstore.entity;

import com.nandanthakur.bookstore.exception.InvalidCartQuantityException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CartTest {

    private final Cart cart = new Cart(new UserAccount("reader@example.com", "hash"));
    private final Book book = new Book("Title", "Author", BigDecimal.TEN);

    @Test
    void combinesTheSameBookByIdUpToTheLimit() {
        Book sameBook = new Book("Title", "Author", BigDecimal.TEN);
        ReflectionTestUtils.setField(book, "id", 1L);
        ReflectionTestUtils.setField(sameBook, "id", 1L);

        cart.addItem(book, 2);
        cart.addItem(sameBook, 8);

        assertThat(cart.getItems()).extracting(CartItem::getQuantity).containsExactly(10);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 11, Integer.MAX_VALUE})
    void rejectsInvalidNewItems(int quantity) {
        assertThatThrownBy(() -> cart.addItem(book, quantity))
                .isInstanceOf(InvalidCartQuantityException.class);
        assertThat(cart.getItems()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 3, Integer.MAX_VALUE})
    void rejectsInvalidIncrementsWithoutChangingTheCart(int quantity) {
        cart.addItem(book, 8);

        assertThatThrownBy(() -> cart.addItem(book, quantity))
                .isInstanceOf(InvalidCartQuantityException.class);
        assertThat(cart.getItems()).extracting(CartItem::getQuantity).containsExactly(8);
    }

    @Test
    void replacesQuantityInsteadOfAddingIt() {
        ReflectionTestUtils.setField(book, "id", 1L);
        cart.addItem(book, 8);
        cart.updateItem(1L, 3);
        assertThat(cart.getItems()).extracting(CartItem::getQuantity).containsExactly(3);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 11})
    void rejectsInvalidReplacementsWithoutChangingTheItem(int quantity) {
        ReflectionTestUtils.setField(book, "id", 1L);
        cart.addItem(book, 2);

        assertThatThrownBy(() -> cart.updateItem(1L, quantity))
                .isInstanceOf(InvalidCartQuantityException.class);
        assertThat(cart.getItems()).extracting(CartItem::getQuantity).containsExactly(2);
    }
}
