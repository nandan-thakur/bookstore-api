package com.nandanthakur.bookstore.repository;

import com.nandanthakur.bookstore.entity.Cart;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CartRepository extends JpaRepository<Cart, Long> {

    @EntityGraph(attributePaths = {"items", "items.book"})
    Optional<Cart> findByOwnerEmail(String email);

    // Checkout loads books separately under a write lock.
    @EntityGraph(attributePaths = "items")
    Optional<Cart> findForCheckoutByOwnerEmail(String email);
}
