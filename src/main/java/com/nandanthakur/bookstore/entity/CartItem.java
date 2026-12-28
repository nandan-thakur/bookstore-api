package com.nandanthakur.bookstore.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Objects;

@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "cart_items", uniqueConstraints = @UniqueConstraint(columnNames = {"cart_id", "book_id"}))
public class CartItem {

    public static final int MAX_QUANTITY = 10;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cart_id", nullable = false)
    private Cart cart;

    @Getter
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @Getter
    @Column(nullable = false)
    private int quantity;

    CartItem(Cart cart, Book book, int quantity) {
        this.cart = Objects.requireNonNull(cart, "Cart is required.");
        this.book = Objects.requireNonNull(book, "Book is required.");
        this.quantity = QuantityChange.SET.apply(0, quantity);
    }

    public BigDecimal getSubtotal() {
        return book.getPrice().multiply(BigDecimal.valueOf(quantity));
    }

    static boolean isValidQuantity(int quantity) {
        return quantity >= 1 && quantity <= MAX_QUANTITY;
    }

    boolean matches(Book candidate) {
        return book == candidate || (book.getId() != null && book.getId().equals(candidate.getId()));
    }

    void changeQuantity(QuantityChange change, int requested) {
        quantity = change.apply(quantity, requested);
    }
}
