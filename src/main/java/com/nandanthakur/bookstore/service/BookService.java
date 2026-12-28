package com.nandanthakur.bookstore.service;

import com.nandanthakur.bookstore.dto.PageResponse;
import com.nandanthakur.bookstore.dto.book.BookResponse;
import com.nandanthakur.bookstore.repository.BookRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@RequiredArgsConstructor
@Service
public class BookService {

    private final BookRepository bookRepository;

    @Transactional(readOnly = true)
    public PageResponse<BookResponse> getBooks(int page, int size) {
        Page<BookResponse> books = bookRepository.findAll(PageRequest.of(page, size, Sort.by("id")))
                .map(book -> new BookResponse(book.getId(), book.getTitle(), book.getAuthor(), book.getPrice()));
        return PageResponse.from(books);
    }
}
