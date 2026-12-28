package com.nandanthakur.bookstore.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class OrderIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String token;
    private Long cleanCodeId;
    private Long effectiveJavaId;

    @BeforeEach
    void setUp() throws Exception {
        token = registerAndLogin();
        cleanCodeId = bookId("Clean Code");
        effectiveJavaId = bookId("Effective Java");
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void checkoutLogsOrderReferenceWithoutCredentials(CapturedOutput output) throws Exception {
        addItem(token, cleanCodeId, 1);
        String key = UUID.randomUUID().toString();
        MvcResult result = checkout(token, key).andExpect(status().isCreated()).andReturn();
        Number orderId = JsonPath.read(result.getResponse().getContentAsString(), "$.id");

        assertThat(output.getAll()).contains("orderId=" + orderId)
                .doesNotContain("@example.com", "bookstore-password", token.substring("Bearer ".length()), key);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "invalid", "1-2-3-4-5"})
    void rejectsMissingOrMalformedKeysBeforeProcessingCheckout(String key) throws Exception {
        addItem(token, cleanCodeId, 1);
        var request = post("/api/orders").header(HttpHeaders.AUTHORIZATION, token);
        if (key != null) {
            request.header("Idempotency-Key", key);
        }
        mockMvc.perform(request)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        orderPage(0, 10).andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void replaysTheOriginalOrderWithoutTouchingANewCart() throws Exception {
        Long bookId = createBookWithStock(3);
        String key = UUID.randomUUID().toString();
        addItem(token, bookId, 2);
        var original = checkout(token, key).andExpect(status().isCreated()).andReturn().getResponse();

        checkout(token, key)
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, original.getHeader(HttpHeaders.LOCATION)))
                .andExpect(content().json(original.getContentAsString()));

        addItem(token, bookId, 1);
        checkout(token, key).andExpect(content().json(original.getContentAsString()));
        assertThat(stock(bookId)).isEqualTo(1);
        orderPage(0, 10).andExpect(jsonPath("$.totalItems").value(1));
        mockMvc.perform(get("/api/cart").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.items[0].quantity").value(1));

        checkout(token).andExpect(status().isCreated());
        orderPage(0, 10).andExpect(jsonPath("$.totalItems").value(2));
        assertThat(stock(bookId)).isZero();
    }

    @Test
    void sameKeyIsIndependentForDifferentCustomers() throws Exception {
        String otherToken = registerAndLogin();
        String key = UUID.randomUUID().toString();
        addItem(token, cleanCodeId, 1);
        addItem(otherToken, effectiveJavaId, 1);
        checkout(token, key).andExpect(status().isCreated())
                .andExpect(jsonPath("$.items[0].bookId").value(cleanCodeId.intValue()));
        checkout(otherToken, key).andExpect(status().isCreated())
                .andExpect(jsonPath("$.items[0].bookId").value(effectiveJavaId.intValue()));
    }

    @Test
    void concurrentRetriesReturnTheSameOrderAndDeductStockOnce() throws Exception {
        Long bookId = createBookWithStock(2);
        addItem(token, bookId, 1);
        String key = UUID.randomUUID().toString();
        CyclicBarrier start = new CyclicBarrier(2);
        Callable<String> attempt = () -> {
            start.await(10, TimeUnit.SECONDS);
            return checkout(token, key).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        };
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<String> first = executor.submit(attempt);
            Future<String> second = executor.submit(attempt);
            assertThat(first.get(15, TimeUnit.SECONDS)).isEqualTo(second.get(15, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }
        assertThat(stock(bookId)).isEqualTo(1);
        orderPage(0, 10).andExpect(jsonPath("$.totalItems").value(1));
    }

    @Test
    void checkoutCreatesAnOrderWithServerCalculatedTotalsAndClearsTheCart() throws Exception {
        int cleanCodeBefore = stock(cleanCodeId);
        int effectiveJavaBefore = stock(effectiveJavaId);
        addItem(token, cleanCodeId, 2);
        addItem(token, effectiveJavaId, 1);

        MvcResult result = checkout(token)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.createdAt").isString())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].bookId").value(cleanCodeId.intValue()))
                .andExpect(jsonPath("$.items[0].title").value("Clean Code"))
                .andExpect(jsonPath("$.items[0].author").value("Robert C. Martin"))
                .andExpect(jsonPath("$.items[0].unitPrice").value(29.99))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].subtotal").value(59.98))
                .andExpect(jsonPath("$.items[1].subtotal").value(34.99))
                .andExpect(jsonPath("$.total").value(94.97))
                .andReturn();

        Number orderId = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION)).isEqualTo("/api/orders/" + orderId);
        assertThat(stock(cleanCodeId)).isEqualTo(cleanCodeBefore - 2);
        assertThat(stock(effectiveJavaId)).isEqualTo(effectiveJavaBefore - 1);

        getOrder(token, orderId.longValue())
                .andExpect(status().isOk())
                .andExpect(content().json(result.getResponse().getContentAsString()));

        mockMvc.perform(get("/api/cart").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.total").value(0));

        checkout(token).andExpect(status().isBadRequest());
    }

    @Test
    void rejectsAnEmptyCartWithoutCreatingAnOrder() throws Exception {
        Integer before = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM customer_orders", Integer.class);

        checkout(token)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400));

        Integer after = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM customer_orders", Integer.class);
        assertThat(after).isEqualTo(before);
    }

    @Test
    void insufficientStockRollsBackTheWholeOrderAndKeepsTheCart() throws Exception {
        Long available = createBookWithStock(4);
        Long limited = createBookWithStock(1);
        addItem(token, available, 3);
        addItem(token, limited, 2);
        assertThat(stock(available)).isEqualTo(4);
        assertThat(stock(limited)).isEqualTo(1);

        checkout(token)
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.bookId").value(limited.intValue()))
                .andExpect(jsonPath("$.availableQuantity").value(1));

        assertThat(stock(available)).isEqualTo(4);
        assertThat(stock(limited)).isEqualTo(1);
        orderPage(0, 10).andExpect(jsonPath("$.totalItems").value(0));
        mockMvc.perform(get("/api/cart").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.items[1].quantity").value(2));
    }

    @Test
    void onlyOneCustomerCanBuyTheLastCopy() throws Exception {
        String otherToken = registerAndLogin();
        Long bookId = createBookWithStock(1);
        addItem(token, bookId, 1);
        addItem(otherToken, bookId, 1);

        CyclicBarrier start = new CyclicBarrier(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> first = executor.submit(() -> checkoutTogether(start, token));
            Future<Integer> second = executor.submit(() -> checkoutTogether(start, otherToken));
            int firstStatus = first.get(15, TimeUnit.SECONDS);
            assertThat(List.of(firstStatus, second.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(201, 409);
            String losingToken = firstStatus == 409 ? token : otherToken;
            mockMvc.perform(get("/api/cart").header(HttpHeaders.AUTHORIZATION, losingToken))
                    .andExpect(jsonPath("$.items[0].bookId").value(bookId.intValue()));
        } finally {
            executor.shutdownNow();
        }
        assertThat(stock(bookId)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM order_items WHERE book_id = ?",
                Integer.class, bookId)).isEqualTo(1);
    }

    private int checkoutTogether(CyclicBarrier start, String authorization) throws Exception {
        start.await(10, TimeUnit.SECONDS);
        return checkout(authorization).andReturn().getResponse().getStatus();
    }

    private Long createBookWithStock(int quantity) {
        String title = "Inventory " + UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO books (title, author, price, available_quantity) VALUES (?, ?, ?, ?)",
                title, "Test Author", BigDecimal.TEN, quantity);
        return bookId(title);
    }

    private int stock(Long bookId) {
        return jdbcTemplate.queryForObject("SELECT available_quantity FROM books WHERE id = ?", Integer.class, bookId);
    }

    @Test
    void cartUsesCurrentPricesAndOrderPreservesTheCheckoutPrice() throws Exception {
        String title = "Snapshot Test " + UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO books (title, author, price, available_quantity) VALUES (?, ?, ?, 3)",
                title, "Original Author", new BigDecimal("12.25"));
        Long bookId = bookId(title);
        addItem(token, bookId, 3);

        jdbcTemplate.update("UPDATE books SET price = ? WHERE id = ?", new BigDecimal("15.25"), bookId);
        mockMvc.perform(get("/api/cart").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].unitPrice").value(15.25))
                .andExpect(jsonPath("$.items[0].subtotal").value(45.75))
                .andExpect(jsonPath("$.total").value(45.75));

        String response = checkout(token)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number orderId = JsonPath.read(response, "$.id");

        jdbcTemplate.update("UPDATE books SET title = ?, author = ?, price = ? WHERE id = ?",
                "Updated Title", "Updated Author", new BigDecimal("99.99"), bookId);

        getOrder(token, orderId.longValue())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].bookId").value(bookId.intValue()))
                .andExpect(jsonPath("$.items[0].title").value(title))
                .andExpect(jsonPath("$.items[0].author").value("Original Author"))
                .andExpect(jsonPath("$.items[0].unitPrice").value(15.25))
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.items[0].subtotal").value(45.75))
                .andExpect(jsonPath("$.total").value(45.75));

        jdbcTemplate.update("DELETE FROM books WHERE id = ?", bookId);
        getOrder(token, orderId.longValue())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].title").value(title));
    }

    @Test
    void checkoutAndOrderRetrievalAreScopedToTheAuthenticatedUser() throws Exception {
        String otherToken = registerAndLogin();
        addItem(token, cleanCodeId, 1);

        checkout(otherToken).andExpect(status().isBadRequest());

        String response = checkout(token)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number orderId = JsonPath.read(response, "$.id");

        getOrder(otherToken, orderId.longValue()).andExpect(status().isNotFound());
        getOrder(token, orderId.longValue()).andExpect(status().isOk());
    }

    @Test
    void returnsAnEmptyOrderPageWithDefaultSize() throws Exception {
        mockMvc.perform(get("/api/orders").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalItems").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(false));
    }

    @Test
    void pagesOnlyTheOwnersOrdersWithCompleteItemsAndStableOrdering() throws Exception {
        addItem(token, cleanCodeId, 1);
        int firstId = checkoutId();
        addItem(token, cleanCodeId, 1);
        addItem(token, effectiveJavaId, 2);
        int secondId = checkoutId();
        addItem(token, effectiveJavaId, 2);
        int oldestId = checkoutId();

        jdbcTemplate.update("UPDATE customer_orders SET created_at = '2025-01-02' WHERE id IN (?, ?)",
                firstId, secondId);
        jdbcTemplate.update("UPDATE customer_orders SET created_at = '2025-01-01' WHERE id = ?", oldestId);
        String otherToken = registerAndLogin();
        addItem(otherToken, cleanCodeId, 1);
        checkout(otherToken).andExpect(status().isCreated());

        orderPage(0, 2)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].id").value(secondId))
                .andExpect(jsonPath("$.items[0].items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].total").value(99.97))
                .andExpect(jsonPath("$.items[1].id").value(firstId))
                .andExpect(jsonPath("$.items[1].total").value(29.99))
                .andExpect(jsonPath("$.totalItems").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.hasNext").value(true))
                .andExpect(jsonPath("$.hasPrevious").value(false));

        orderPage(1, 2)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].id").value(oldestId))
                .andExpect(jsonPath("$.hasNext").value(false))
                .andExpect(jsonPath("$.hasPrevious").value(true));

        orderPage(2, 2)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.totalItems").value(3));
    }

    @ParameterizedTest
    @CsvSource({"-1,10", "0,0", "0,101"})
    void rejectsInvalidOrderPagination(int page, int size) throws Exception {
        orderPage(page, size)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    private ResultActions orderPage(int page, int size) throws Exception {
        return mockMvc.perform(get("/api/orders").header(HttpHeaders.AUTHORIZATION, token)
                .param("page", Integer.toString(page)).param("size", Integer.toString(size)));
    }

    private int checkoutId() throws Exception {
        String response = checkout(token).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    @Test
    void requiresAuthenticationForOrderOperations() throws Exception {
        mockMvc.perform(get("/api/orders")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/orders")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/orders/{orderId}", 1)).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsMissingAndInvalidOrderIdentifiers() throws Exception {
        getOrder(token, Long.MAX_VALUE).andExpect(status().isNotFound());
        getOrder(token, 0L).andExpect(status().isBadRequest());
    }

    @Test
    void concurrentCheckoutsCreateOnlyOneOrder() throws Exception {
        addItem(token, cleanCodeId, 1);
        Integer before = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM customer_orders", Integer.class);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> first = executor.submit(() -> checkout(token).andReturn().getResponse().getStatus());
            Future<Integer> second = executor.submit(() -> checkout(token).andReturn().getResponse().getStatus());

            assertThat(List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(201, 400);
        } finally {
            executor.shutdownNow();
        }

        Integer after = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM customer_orders", Integer.class);
        assertThat(after).isEqualTo(before + 1);
    }

    private String registerAndLogin() throws Exception {
        String credentials = """
                {"email":"%s@example.com","password":"bookstore-password"}
                """.formatted(UUID.randomUUID());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credentials))
                .andExpect(status().isCreated());

        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(credentials))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        return "Bearer " + JsonPath.read(response, "$.accessToken");
    }

    private Long bookId(String title) {
        return jdbcTemplate.queryForObject("SELECT id FROM books WHERE title = ?", Long.class, title);
    }

    private void addItem(String authorization, Long bookId, int quantity) throws Exception {
        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, authorization)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":%d,\"quantity\":%d}".formatted(bookId, quantity)))
                .andExpect(status().isOk());
    }

    private ResultActions checkout(String authorization) throws Exception {
        return checkout(authorization, UUID.randomUUID().toString());
    }

    private ResultActions checkout(String authorization, String key) throws Exception {
        return mockMvc.perform(post("/api/orders").header(HttpHeaders.AUTHORIZATION, authorization)
                .header("Idempotency-Key", key));
    }

    private ResultActions getOrder(String authorization, Long orderId) throws Exception {
        return mockMvc.perform(get("/api/orders/{orderId}", orderId)
                .header(HttpHeaders.AUTHORIZATION, authorization));
    }
}
