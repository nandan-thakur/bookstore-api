package com.nandanthakur.bookstore.service;

import com.nandanthakur.bookstore.dto.cart.AddCartItemRequest;
import com.nandanthakur.bookstore.entity.Book;
import com.nandanthakur.bookstore.entity.Cart;
import com.nandanthakur.bookstore.entity.UserAccount;
import com.nandanthakur.bookstore.exception.InvalidCartQuantityException;
import com.nandanthakur.bookstore.mapper.CartMapper;
import com.nandanthakur.bookstore.repository.BookRepository;
import com.nandanthakur.bookstore.repository.CartRepository;
import com.nandanthakur.bookstore.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private BookRepository bookRepository;

    @Mock
    private UserAccountRepository userAccountRepository;

    @Mock
    private CartMapper cartMapper;

    @InjectMocks
    private CartService cartService;

    @Test
    void rejectsAddingQuantityBeyondPerBookMaximum() {
        String email = "reader@example.com";
        UserAccount owner = new UserAccount(email, "hashed");
        Book book = new Book("Clean Code", "Robert C. Martin", new BigDecimal("29.99"));
        ReflectionTestUtils.setField(book, "id", 1L);

        Cart cart = new Cart(owner);
        cart.addItem(book, 8);

        when(userAccountRepository.findByEmailForUpdate(email)).thenReturn(Optional.of(owner));
        when(bookRepository.findById(1L)).thenReturn(Optional.of(book));
        when(cartRepository.findByOwnerEmail(email)).thenReturn(Optional.of(cart));

        assertThatThrownBy(() -> cartService.addItem(email, new AddCartItemRequest(1L, 3)))
                .isInstanceOf(InvalidCartQuantityException.class);

        assertThat(cart.getItems()).hasSize(1);
        assertThat(cart.getItems().get(0).getQuantity()).isEqualTo(8);
    }
}
