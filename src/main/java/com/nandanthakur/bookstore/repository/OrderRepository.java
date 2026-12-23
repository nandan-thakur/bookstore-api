package com.nandanthakur.bookstore.repository;

import com.nandanthakur.bookstore.entity.CustomerOrder;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<CustomerOrder, Long> {

    @EntityGraph(attributePaths = "items")
    Optional<CustomerOrder> findByIdAndOwnerEmail(Long id, String email);

    @EntityGraph(attributePaths = "items")
    List<CustomerOrder> findByOwnerEmailOrderByCreatedAtDesc(String email);
}
