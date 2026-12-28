package com.nandanthakur.bookstore.service;

import com.nandanthakur.bookstore.dto.PageResponse;
import com.nandanthakur.bookstore.dto.order.OrderResponse;
import com.nandanthakur.bookstore.entity.Book;
import com.nandanthakur.bookstore.entity.Cart;
import com.nandanthakur.bookstore.entity.CartItem;
import com.nandanthakur.bookstore.entity.CustomerOrder;
import com.nandanthakur.bookstore.entity.UserAccount;
import com.nandanthakur.bookstore.exception.EmptyCartException;
import com.nandanthakur.bookstore.exception.ResourceNotFoundException;
import com.nandanthakur.bookstore.mapper.OrderMapper;
import com.nandanthakur.bookstore.repository.BookRepository;
import com.nandanthakur.bookstore.repository.CartRepository;
import com.nandanthakur.bookstore.repository.OrderRepository;
import com.nandanthakur.bookstore.repository.UserAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@RequiredArgsConstructor
@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final BookRepository bookRepository;
    private final UserAccountRepository userAccountRepository;
    private final OrderMapper orderMapper;

    @Transactional
    public OrderResponse placeOrder(String email, UUID idempotencyKey) {
        UserAccount owner = userAccountRepository.findByEmailForUpdate(email)
                .orElseThrow(() -> new UsernameNotFoundException("User account not found."));

        // A retry can arrive after the customer has already started a new cart.
        Optional<CustomerOrder> existing = orderRepository.findByOwnerAndIdempotencyKey(owner, idempotencyKey);
        if (existing.isPresent()) {
            return orderMapper.toResponse(existing.get());
        }

        Cart cart = cartRepository.findForCheckoutByOwnerEmail(email)
                .orElseThrow(EmptyCartException::new);
        List<CartItem> items = cart.getItems();
        if (items.isEmpty()) {
            throw new EmptyCartException();
        }

        Map<Long, Book> books = lockBooks(items);
        CustomerOrder order = new CustomerOrder(owner, Instant.now().truncatedTo(ChronoUnit.MILLIS), idempotencyKey);
        for (CartItem item : items) {
            Book book = books.get(item.getBook().getId());
            book.deductStock(item.getQuantity());
            order.addItem(book, item.getQuantity());
        }
        CustomerOrder savedOrder = orderRepository.save(order);
        cart.clear();
        log.info("Checkout saved orderId={} with {} line items", savedOrder.getId(), items.size());

        return orderMapper.toResponse(savedOrder);
    }

    private Map<Long, Book> lockBooks(List<CartItem> items) {
        List<Long> ids = items.stream().map(item -> item.getBook().getId()).toList();
        return bookRepository.findByIdInOrderByIdAsc(ids).stream()
                .collect(Collectors.toMap(Book::getId, Function.identity()));
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> getOrders(String email, int page, int size) {
        // Page orders before fetching their items so a multi-item order occupies one slot.
        Page<Long> ids = orderRepository.findOrderIdsByOwnerEmail(email, PageRequest.of(page, size));
        Map<Long, OrderResponse> orders = ids.isEmpty() ? Map.of() :
                orderRepository.findByOwnerEmailAndIdIn(email, ids.getContent()).stream()
                        .collect(Collectors.toMap(CustomerOrder::getId, orderMapper::toResponse));

        // An IN query does not preserve the original page order.
        return PageResponse.from(ids.map(orders::get));
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(String email, Long orderId) {
        return orderRepository.findByIdAndOwnerEmail(orderId, email)
                .map(orderMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found."));
    }
}
