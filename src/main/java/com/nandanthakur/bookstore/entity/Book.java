package com.nandanthakur.bookstore.entity;

import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "books", check = @CheckConstraint(name = "ck_books_price_positive", constraint = "price > 0"))
public class Book {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String author;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    public Book(String title, String author, BigDecimal price) {
        this.title = requireText(title, "title");
        this.author = requireText(author, "author");
        if (price == null || price.signum() <= 0) {
            throw new IllegalArgumentException("Book price must be greater than zero.");
        }
        this.price = price;
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Book " + field + " must not be blank.");
        }
        return value;
    }
}
