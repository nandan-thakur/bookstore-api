package com.nandanthakur.bookstore.repository;

import com.nandanthakur.bookstore.entity.Book;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookRepository extends JpaRepository<Book, Long> {
}
