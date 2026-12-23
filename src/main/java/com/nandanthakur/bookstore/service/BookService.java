package com.nandanthakur.bookstore.service;

import com.nandanthakur.bookstore.dto.book.BookResponse;
import com.nandanthakur.bookstore.repository.BookRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class BookService {

    private final BookRepository bookRepository;

    public BookService(BookRepository bookRepository) {
        this.bookRepository = bookRepository;
    }

    @Transactional(readOnly = true)
    public List<BookResponse> getBooks() {
        return bookRepository.findAll(Sort.by("id"))
                .stream()
                .map(book -> new BookResponse(book.getId(), book.getTitle(), book.getAuthor(), book.getPrice()))
                .toList();
    }
}
