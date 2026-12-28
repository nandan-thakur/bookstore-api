package com.nandanthakur.bookstore.repository;

import com.nandanthakur.bookstore.entity.Book;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.List;

public interface BookRepository extends JpaRepository<Book, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Book> findByIdInOrderByIdAsc(List<Long> ids);
}
