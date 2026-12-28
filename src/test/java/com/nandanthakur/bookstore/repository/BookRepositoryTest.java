package com.nandanthakur.bookstore.repository;

import com.nandanthakur.bookstore.entity.Book;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class BookRepositoryTest {

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private EntityManager entityManager;

    @ParameterizedTest
    @ValueSource(strings = {"0.00", "-0.01"})
    void databaseRejectsNonPositivePrices(BigDecimal price, @Autowired JdbcTemplate jdbc) {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO books (title, author, price, available_quantity) VALUES (?, ?, ?, 1)", "Title", "Author", price))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsNegativeStock(@Autowired JdbcTemplate jdbc) {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO books (title, author, price, available_quantity) VALUES ('Title', 'Author', 10, -1)"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void persistsBookDetailsWithAnAssignedId() {
        Book saved = bookRepository.saveAndFlush(new Book("The Test Book", "Test Author", new BigDecimal("12.95")));

        assertThat(saved.getId()).isNotNull();
        entityManager.clear();
        Book retrieved = bookRepository.findById(saved.getId()).orElseThrow();
        assertThat(retrieved.getTitle()).isEqualTo("The Test Book");
        assertThat(retrieved.getAuthor()).isEqualTo("Test Author");
        assertThat(retrieved.getPrice()).isEqualByComparingTo("12.95");
    }
}
