package com.nandanthakur.bookstore.repository;

import com.nandanthakur.bookstore.entity.Book;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class BookRepositoryTest {

    @Autowired
    private BookRepository bookRepository;

    @Autowired
    private EntityManager entityManager;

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
