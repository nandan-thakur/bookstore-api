package com.nandanthakur.bookstore.service;

import com.nandanthakur.bookstore.dto.cart.AddCartItemRequest;
import com.nandanthakur.bookstore.dto.cart.CartResponse;
import com.nandanthakur.bookstore.dto.cart.UpdateCartItemRequest;
import com.nandanthakur.bookstore.entity.Book;
import com.nandanthakur.bookstore.entity.Cart;
import com.nandanthakur.bookstore.entity.UserAccount;
import com.nandanthakur.bookstore.exception.ResourceNotFoundException;
import com.nandanthakur.bookstore.mapper.CartMapper;
import com.nandanthakur.bookstore.repository.BookRepository;
import com.nandanthakur.bookstore.repository.CartRepository;
import com.nandanthakur.bookstore.repository.UserAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Slf4j
@RequiredArgsConstructor
@Service
public class CartService {

    private final CartRepository cartRepository;
    private final BookRepository bookRepository;
    private final UserAccountRepository userAccountRepository;
    private final CartMapper cartMapper;

    @Transactional(readOnly = true)
    public CartResponse getCart(String email) {
        return cartRepository.findByOwnerEmail(email)
                .map(cartMapper::toResponse)
                .orElseGet(() -> new CartResponse(List.of(), BigDecimal.ZERO));
    }

    @Transactional
    public CartResponse addItem(String email, AddCartItemRequest request) {
        UserAccount owner = lockOwner(email);
        Book book = bookRepository.findById(request.bookId())
                .orElseThrow(() -> new ResourceNotFoundException("Book not found."));

        Cart cart = cartRepository.findByOwnerEmail(email)
                .orElseGet(() -> cartRepository.save(new Cart(owner)));

        cart.addItem(book, request.quantity());

        log.debug("Added book to cart, bookId={}, quantity={}", request.bookId(), request.quantity());
        return cartMapper.toResponse(cart);
    }

    @Transactional
    public CartResponse updateItem(String email, Long bookId, UpdateCartItemRequest request) {
        lockOwner(email);
        Cart cart = requireCart(email);
        cart.updateItem(bookId, request.quantity());
        log.debug("Updated cart item, bookId={}, quantity={}", bookId, request.quantity());
        return cartMapper.toResponse(cart);
    }

    @Transactional
    public void removeItem(String email, Long bookId) {
        lockOwner(email);
        Cart cart = requireCart(email);
        cart.removeItem(bookId);
        log.debug("Removed cart item, bookId={}", bookId);
    }

    private UserAccount lockOwner(String email) {
        // Lock even before the cart exists so concurrent first additions cannot create separate carts.
        return userAccountRepository.findByEmailForUpdate(email)
                .orElseThrow(() -> new UsernameNotFoundException("User account not found."));
    }

    private Cart requireCart(String email) {
        return cartRepository.findByOwnerEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found."));
    }
}
