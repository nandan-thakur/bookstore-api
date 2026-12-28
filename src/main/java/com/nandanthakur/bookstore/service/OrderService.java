package com.nandanthakur.bookstore.service;

import com.nandanthakur.bookstore.dto.order.OrderItemResponse;
import com.nandanthakur.bookstore.dto.order.OrderResponse;
import com.nandanthakur.bookstore.entity.Cart;
import com.nandanthakur.bookstore.entity.CustomerOrder;
import com.nandanthakur.bookstore.entity.OrderItem;
import com.nandanthakur.bookstore.entity.UserAccount;
import com.nandanthakur.bookstore.exception.EmptyCartException;
import com.nandanthakur.bookstore.exception.ResourceNotFoundException;
import com.nandanthakur.bookstore.repository.CartRepository;
import com.nandanthakur.bookstore.repository.OrderRepository;
import com.nandanthakur.bookstore.repository.UserAccountRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Slf4j
@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final UserAccountRepository userAccountRepository;

    public OrderService(OrderRepository orderRepository, CartRepository cartRepository,
                        UserAccountRepository userAccountRepository) {
        this.orderRepository = orderRepository;
        this.cartRepository = cartRepository;
        this.userAccountRepository = userAccountRepository;
    }

    @Transactional
    public OrderResponse placeOrder(String email) {
        UserAccount owner = userAccountRepository.findByEmailForUpdate(email)
                .orElseThrow(() -> new UsernameNotFoundException("User account not found."));

        Cart cart = cartRepository.findByOwnerEmail(email)
                .filter(existingCart -> !existingCart.getItems().isEmpty())
                .orElseThrow(EmptyCartException::new);

        CustomerOrder order = new CustomerOrder(owner, Instant.now().truncatedTo(ChronoUnit.MILLIS));
        cart.getItems().forEach(item -> order.addItem(item.getBook(), item.getQuantity()));
        CustomerOrder savedOrder = orderRepository.save(order);
        cart.clear();
        log.info("Checkout saved orderId={} with {} line items", savedOrder.getId(), savedOrder.getItems().size());

        return toResponse(savedOrder);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getOrders(String email) {
        return orderRepository.findByOwnerEmailOrderByCreatedAtDesc(email).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(String email, Long orderId) {
        return orderRepository.findByIdAndOwnerEmail(orderId, email)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found."));
    }

    private OrderResponse toResponse(CustomerOrder order) {
        List<OrderItemResponse> items = order.getItems().stream()
                .map(this::toItemResponse)
                .toList();

        return new OrderResponse(order.getId(), order.getCreatedAt(), items, order.getTotal());
    }

    private OrderItemResponse toItemResponse(OrderItem item) {
        return new OrderItemResponse(item.getBookId(), item.getTitle(), item.getAuthor(), item.getUnitPrice(),
                item.getQuantity(), item.getSubtotal());
    }
}
