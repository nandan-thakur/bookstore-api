package com.nandanthakur.bookstore.repository;

import com.nandanthakur.bookstore.entity.CustomerOrder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<CustomerOrder, Long> {

    @EntityGraph(attributePaths = "items")
    Optional<CustomerOrder> findByIdAndOwnerEmail(Long id, String email);

    @Query("""
            select o.id from CustomerOrder o
            where o.owner.email = :email
            order by o.createdAt desc, o.id desc
            """)
    Page<Long> findOrderIdsByOwnerEmail(String email, Pageable pageable);

    @EntityGraph(attributePaths = "items")
    List<CustomerOrder> findByOwnerEmailAndIdIn(String email, List<Long> ids);
}
