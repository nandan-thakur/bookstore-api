package com.nandanthakur.bookstore.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CartIntegrationTest {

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
    void returnsAnEmptyCartForANewUser() throws Exception {
        getCart(token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void addsABookAndPersistsTheCalculatedSubtotal() throws Exception {
        addItem(token, cleanCodeId, 2)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].bookId").value(cleanCodeId.intValue()))
                .andExpect(jsonPath("$.items[0].title").value("Clean Code"))
                .andExpect(jsonPath("$.items[0].author").value("Robert C. Martin"))
                .andExpect(jsonPath("$.items[0].unitPrice").value(29.99))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].subtotal").value(59.98))
                .andExpect(jsonPath("$.total").value(59.98));

        getCart(token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.total").value(59.98));
    }

    @Test
    void incrementsAnExistingItemAndTotalsDifferentBooks() throws Exception {
        addItem(token, cleanCodeId, 1).andExpect(status().isOk());
        addItem(token, cleanCodeId, 2).andExpect(status().isOk());
        addItem(token, effectiveJavaId, 1)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.items[0].subtotal").value(89.97))
                .andExpect(jsonPath("$.items[1].subtotal").value(34.99))
                .andExpect(jsonPath("$.total").value(124.96));
    }

    @Test
    void updatesAnItemToTheRequestedQuantity() throws Exception {
        addItem(token, cleanCodeId, 1).andExpect(status().isOk());

        updateItem(token, cleanCodeId, 4)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(4))
                .andExpect(jsonPath("$.total").value(119.96));

        getCart(token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(4));
    }

    @Test
    void removesAnItemAndUpdatesTheTotal() throws Exception {
        addItem(token, cleanCodeId, 2).andExpect(status().isOk());
        addItem(token, effectiveJavaId, 1).andExpect(status().isOk());

        removeItem(token, cleanCodeId).andExpect(status().isNoContent());

        getCart(token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].bookId").value(effectiveJavaId.intValue()))
                .andExpect(jsonPath("$.total").value(34.99));

        removeItem(token, effectiveJavaId).andExpect(status().isNoContent());
        getCart(token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)))
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void rejectsUnknownBooks() throws Exception {
        addItem(token, Long.MAX_VALUE, 1)
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void rejectsInvalidBookIdentifiers() throws Exception {
        addItem(token, 0L, 1)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.bookId").isString());

        updateItem(token, -1L, 1)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.bookId").isString());

        mockMvc.perform(delete("/api/cart/items/{bookId}", "invalid")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void rejectsMissingAndNonPositiveQuantities() throws Exception {
        addItem(token, cleanCodeId, 0)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.quantity").isString());

        mockMvc.perform(post("/api/cart/items")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":%d}".formatted(cleanCodeId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.quantity").isString());

        addItem(token, cleanCodeId, 1).andExpect(status().isOk());
        updateItem(token, cleanCodeId, -1)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.quantity").isString());

        getCart(token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(1));
    }

    @Test
    void isolatesEachUsersCart() throws Exception {
        String otherToken = registerAndLogin();
        addItem(token, cleanCodeId, 2).andExpect(status().isOk());

        getCart(otherToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(0)));
        updateItem(otherToken, cleanCodeId, 4).andExpect(status().isNotFound());
        removeItem(otherToken, cleanCodeId).andExpect(status().isNotFound());

        getCart(token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(2));
    }

    @Test
    void requiresAuthenticationForAllCartOperations() throws Exception {
        mockMvc.perform(get("/api/cart")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/cart/items")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/cart/items/{bookId}", cleanCodeId)).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/cart/items/{bookId}", cleanCodeId)).andExpect(status().isUnauthorized());
    }

    @Test
    void concurrentAddsKeepOneCartItemWithTheCorrectQuantity() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<?> first = executor.submit(() -> {
                addItem(token, cleanCodeId, 1).andExpect(status().isOk());
                return null;
            });
            Future<?> second = executor.submit(() -> {
                addItem(token, cleanCodeId, 1).andExpect(status().isOk());
                return null;
            });
            first.get(15, TimeUnit.SECONDS);
            second.get(15, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }

        getCart(token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.total").value(59.98));
    }

    @Test
    void rejectsQuantitiesExceedingThePerBookLimit() throws Exception {
        addItem(token, cleanCodeId, 11)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.quantity").isString());

        addItem(token, cleanCodeId, 8).andExpect(status().isOk());

        addItem(token, cleanCodeId, 3)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        updateItem(token, cleanCodeId, 11)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.quantity").isString());

        getCart(token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(8));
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

    private ResultActions getCart(String authorization) throws Exception {
        return mockMvc.perform(get("/api/cart").header(HttpHeaders.AUTHORIZATION, authorization));
    }

    private ResultActions addItem(String authorization, Long bookId, int quantity) throws Exception {
        return mockMvc.perform(post("/api/cart/items")
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"bookId\":%d,\"quantity\":%d}".formatted(bookId, quantity)));
    }

    private ResultActions updateItem(String authorization, Long bookId, int quantity) throws Exception {
        return mockMvc.perform(put("/api/cart/items/{bookId}", bookId)
                .header(HttpHeaders.AUTHORIZATION, authorization)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":%d}".formatted(quantity)));
    }

    private ResultActions removeItem(String authorization, Long bookId) throws Exception {
        return mockMvc.perform(delete("/api/cart/items/{bookId}", bookId)
                .header(HttpHeaders.AUTHORIZATION, authorization));
    }
}
