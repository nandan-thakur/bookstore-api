package com.nandanthakur.bookstore.service;

import com.nandanthakur.bookstore.dto.cart.AddCartItemRequest;
import com.nandanthakur.bookstore.dto.cart.CartItemResponse;
import com.nandanthakur.bookstore.dto.cart.CartResponse;
import com.nandanthakur.bookstore.dto.cart.UpdateCartItemRequest;
import com.nandanthakur.bookstore.entity.Book;
import com.nandanthakur.bookstore.entity.Cart;
import com.nandanthakur.bookstore.entity.CartItem;
import com.nandanthakur.bookstore.entity.UserAccount;
import com.nandanthakur.bookstore.exception.InvalidCartQuantityException;
import com.nandanthakur.bookstore.exception.ResourceNotFoundException;
import com.nandanthakur.bookstore.repository.BookRepository;
import com.nandanthakur.bookstore.repository.CartRepository;
import com.nandanthakur.bookstore.repository.UserAccountRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
public class CartService {

    public static final int MAX_ITEM_QUANTITY = 10;

    private final CartRepository cartRepository;
    private final BookRepository bookRepository;
    private final UserAccountRepository userAccountRepository;

    public CartService(CartRepository cartRepository, BookRepository bookRepository,
                       UserAccountRepository userAccountRepository) {
        this.cartRepository = cartRepository;
        this.bookRepository = bookRepository;
        this.userAccountRepository = userAccountRepository;
    }

    @Transactional(readOnly = true)
    public CartResponse getCart(String email) {
        return cartRepository.findByOwnerEmail(email)
                .map(this::toResponse)
                .orElseGet(() -> new CartResponse(List.of(), BigDecimal.ZERO));
    }

    @Transactional
    public CartResponse addItem(String email, AddCartItemRequest request) {
        UserAccount owner = lockOwner(email);
        Book book = bookRepository.findById(request.bookId())
                .orElseThrow(() -> new ResourceNotFoundException("Book not found."));

        Cart cart = cartRepository.findByOwnerEmail(email)
                .orElseGet(() -> cartRepository.save(new Cart(owner)));

        Optional<CartItem> existingItem = findItem(cart, request.bookId());
        if (existingItem.isPresent()) {
            CartItem item = existingItem.get();
            if (request.quantity() > MAX_ITEM_QUANTITY - item.getQuantity()) {
                throw new InvalidCartQuantityException();
            }
            item.updateQuantity(item.getQuantity() + request.quantity());
        } else {
            cart.addItem(book, request.quantity());
        }

        log.debug("Added book to cart, bookId={}, quantity={}", request.bookId(), request.quantity());
        return toResponse(cart);
    }

    @Transactional
    public CartResponse updateItem(String email, Long bookId, UpdateCartItemRequest request) {
        lockOwner(email);
        Cart cart = requireCart(email);
        requireItem(cart, bookId).updateQuantity(request.quantity());
        log.debug("Updated cart item, bookId={}, quantity={}", bookId, request.quantity());
        return toResponse(cart);
    }

    @Transactional
    public void removeItem(String email, Long bookId) {
        lockOwner(email);
        Cart cart = requireCart(email);
        cart.removeItem(requireItem(cart, bookId));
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

    private Optional<CartItem> findItem(Cart cart, Long bookId) {
        return cart.getItems().stream()
                .filter(item -> item.getBook().getId().equals(bookId))
                .findFirst();
    }

    private CartItem requireItem(Cart cart, Long bookId) {
        return findItem(cart, bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found."));
    }

    private CartResponse toResponse(Cart cart) {
        List<CartItemResponse> items = cart.getItems().stream()
                .map(this::toItemResponse)
                .toList();

        BigDecimal total = items.stream()
                .map(CartItemResponse::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new CartResponse(items, total);
    }

    private CartItemResponse toItemResponse(CartItem item) {
        Book book = item.getBook();
        BigDecimal subtotal = book.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
        return new CartItemResponse(book.getId(), book.getTitle(), book.getAuthor(), book.getPrice(),
                item.getQuantity(), subtotal);
    }
}
