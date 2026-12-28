package com.nandanthakur.bookstore.service;

import com.nandanthakur.bookstore.dto.PageResponse;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.stream.Collectors;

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
