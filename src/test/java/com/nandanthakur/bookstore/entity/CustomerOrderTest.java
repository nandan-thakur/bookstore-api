package com.nandanthakur.bookstore.entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class CustomerOrderTest {

    private final UserAccount owner = new UserAccount("reader@example.com", "hash");
    private final CustomerOrder order = new CustomerOrder(owner, Instant.EPOCH, UUID.randomUUID());
    private final Book book = new Book("Title", "Author", BigDecimal.TEN);

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 11})
    void invalidQuantityLeavesItemsAndTotalUnchanged(int quantity) {
        ReflectionTestUtils.setField(book, "id", 1L);
        order.addItem(book, 2);
        Book anotherBook = new Book("Another title", "Author", BigDecimal.ONE);
        ReflectionTestUtils.setField(anotherBook, "id", 2L);

        assertThatIllegalArgumentException().isThrownBy(() -> order.addItem(anotherBook, quantity));
        assertThat(order.getItems()).hasSize(1);
        assertThat(order.getTotal()).isEqualByComparingTo("20.00");
    }

    @Test
    void requiresAnExistingBookForTheOrderSnapshot() {
        assertThatIllegalArgumentException().isThrownBy(() -> order.addItem(null, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> order.addItem(book, 1));
        assertThat(order.getItems()).isEmpty();
        assertThat(order.getTotal()).isZero();
    }
}
