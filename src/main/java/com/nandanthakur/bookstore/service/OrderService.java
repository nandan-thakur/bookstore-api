package com.nandanthakur.bookstore.service;

import com.nandanthakur.bookstore.dto.order.OrderResponse;
import com.nandanthakur.bookstore.entity.Cart;
import com.nandanthakur.bookstore.entity.CustomerOrder;
import com.nandanthakur.bookstore.entity.UserAccount;
import com.nandanthakur.bookstore.exception.EmptyCartException;
import com.nandanthakur.bookstore.exception.ResourceNotFoundException;
import com.nandanthakur.bookstore.mapper.OrderMapper;
import com.nandanthakur.bookstore.repository.CartRepository;
import com.nandanthakur.bookstore.repository.OrderRepository;
import com.nandanthakur.bookstore.repository.UserAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Slf4j
@RequiredArgsConstructor
@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final UserAccountRepository userAccountRepository;
    private final OrderMapper orderMapper;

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

        return orderMapper.toResponse(savedOrder);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getOrders(String email) {
        return orderRepository.findByOwnerEmailOrderByCreatedAtDesc(email).stream()
                .map(orderMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(String email, Long orderId) {
        return orderRepository.findByIdAndOwnerEmail(orderId, email)
                .map(orderMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found."));
    }
}
