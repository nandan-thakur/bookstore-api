package com.nandanthakur.bookstore.entity;

import com.nandanthakur.bookstore.exception.ResourceNotFoundException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "carts")
public class Cart {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private UserAccount owner;

    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<CartItem> items = new ArrayList<>();

    public Cart(UserAccount owner) {
        this.owner = Objects.requireNonNull(owner, "Cart owner is required.");
    }

    public List<CartItem> getItems() {
        return List.copyOf(items);
    }

    public BigDecimal getTotal() {
        return items.stream().map(CartItem::getSubtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public void addItem(Book book, int quantity) {
        Objects.requireNonNull(book, "Book is required.");
        items.stream()
                .filter(item -> item.matches(book))
                .findFirst()
                .ifPresentOrElse(item -> item.changeQuantity(QuantityChange.ADD, quantity),
                        () -> items.add(new CartItem(this, book, quantity)));
    }

    public void updateItem(Long bookId, int quantity) {
        requireItem(bookId).changeQuantity(QuantityChange.SET, quantity);
    }

    public void removeItem(Long bookId) {
        items.remove(requireItem(bookId));
    }

    private CartItem requireItem(Long bookId) {
        return items.stream()
                .filter(item -> bookId.equals(item.getBook().getId()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found."));
    }

    public void clear() {
        items.clear();
    }
}
