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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Objects;

@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "order_items")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private CustomerOrder customerOrder;

    @Getter
    @Column(nullable = false)
    private Long bookId;

    @Getter
    @Column(nullable = false)
    private String title;

    @Getter
    @Column(nullable = false)
    private String author;

    @Getter
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal unitPrice;

    @Getter
    @Column(nullable = false)
    private int quantity;

    OrderItem(CustomerOrder customerOrder, Book book, int quantity) {
        if (book == null || book.getId() == null) {
            throw new IllegalArgumentException("An order item requires a saved book.");
        }
        if (!CartItem.isValidQuantity(quantity)) {
            throw new IllegalArgumentException("Order quantity must be between 1 and " + CartItem.MAX_QUANTITY + ".");
        }
        this.customerOrder = Objects.requireNonNull(customerOrder, "Order is required.");
        this.bookId = book.getId();
        this.title = book.getTitle();
        this.author = book.getAuthor();
        this.unitPrice = book.getPrice();
        this.quantity = quantity;
    }

    public BigDecimal getSubtotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
