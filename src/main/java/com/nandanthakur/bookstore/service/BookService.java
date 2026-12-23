package com.nandanthakur.bookstore.service;

import com.nandanthakur.bookstore.dto.book.BookPageResponse;
import com.nandanthakur.bookstore.dto.book.BookResponse;
import com.nandanthakur.bookstore.entity.Book;
import com.nandanthakur.bookstore.repository.BookRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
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
    public BookPageResponse getBooks(int page, int size) {
        Page<Book> result = bookRepository.findAll(PageRequest.of(page, size, Sort.by("id")));
        List<BookResponse> items = result.getContent()
                .stream()
                .map(book -> new BookResponse(book.getId(), book.getTitle(), book.getAuthor(), book.getPrice()))
                .toList();
        return new BookPageResponse(
                items,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.hasNext(),
                result.hasPrevious()
        );
    }
}
