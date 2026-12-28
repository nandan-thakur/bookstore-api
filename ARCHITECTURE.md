# Bookstore API Architecture

## System overview

The Spring Boot REST API serves the separate React TypeScript client. It owns persistence and business rules. H2 stores data in memory for local development.

```mermaid
flowchart LR
    Browser[React client] -->|HTTP / JSON| API[Spring Boot REST API]
    API --> Service[Service layer]
    Service --> Repository[Spring Data JPA]
    Repository --> Database[(H2 in-memory)]
```

The API provides a public book catalog, account registration, authentication, per-user shopping carts and checkout.

## Backend

Base package: `com.nandanthakur.bookstore`.

| Package | Responsibility |
| --- | --- |
| `controller` | HTTP routing and request/response handling. |
| `service` | Business rules and transaction boundaries. |
| `mapper` | MapStruct generates Spring components that convert carts and orders into response records. |
| `repository` | Data access using Spring Data JPA. |
| `entity` | Persistent domain models. |
| `dto` | Typed REST request and response payloads. |
| `config` | Application and security configuration. |
| `security` | Application authentication support. |
| `exception` | Shared API exception handling. |

### Catalog request flow

`GET /api/books` passes through `SecurityConfig`, which permits public catalog reads. `BookController` accepts validated `page` (default `0`, min `0`) and `size` (default `9`, min `1`, max `100`) query parameters and delegates to `BookService`, which reads paginated books sorted by ID through `BookRepository` and maps results to `BookPageResponse` containing `BookResponse` items and pagination metadata (`page`, `size`, `totalItems`, `totalPages`, `hasNext`, `hasPrevious`). `data.sql` seeds 20 sample books on startup.

### Persistence

`Book` maps to the `books` table with a generated ID, title, author and decimal price. `UserAccount` maps to `user_accounts` with a generated ID, unique normalized email and password hash. `Cart` maps to `carts`, with a unique foreign key to its owner. `CartItem` maps to `cart_items`, with foreign keys to the cart and book and a unique constraint on the cart and book combination. `CustomerOrder` maps to `customer_orders`, with a foreign key to its owner, creation time and total. `OrderItem` maps to `order_items`, with a foreign key to its order and a snapshot of the book ID, title, author, unit price and quantity. Hibernate creates the schema and `data.sql` inserts sample books after initialization. The H2 database is recreated when the application restarts. The H2 web console is disabled.

### Authentication

Registration validates the request DTO and uses `AuthService` to store a lowercase email and a salted PBKDF2 password hash. A database uniqueness constraint prevents duplicate email addresses, including concurrent registration attempts. `UserResponse` contains only the account ID and email.

Login uses Spring Security's `AuthenticationManager` and `BookstoreUserDetailsService` to authenticate against stored accounts. On success, `JwtService` creates a signed JWT with the normalized email as its subject, the `bookstore-api` issuer, an issuance time and a one-hour expiration. `LoginResponse` contains the access token and `UserResponse`.

`SecurityConfig` generates a fresh 256-bit HMAC signing key on startup. Spring Security's [OAuth2 Resource Server JWT support](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html) validates HS256 signatures, issuer and expiration on protected requests. The key and database contents share the application's in-memory lifetime.

Authentication is stateless. The client sends `Authorization: Bearer <token>` with each protected request. Spring Security constructs the authenticated principal for that request. HTTP session creation, logout filters and CSRF protection are disabled for this bearer-only API. `AuthController` handles registration and login. `UserController` exposes `GET /api/users/me` and uses the authenticated email to retrieve the current account. The `me` path segment is an alias for the signed-in user.

Sign out is handled by clearing the token and authentication state on the client. Issued access tokens expire naturally and become invalid on API restart. Clients sign in again after expiration.

### Shopping cart

`CartController` serves the authenticated user's cart at `GET /api/cart` and manages its items through `POST /api/cart/items`, `PUT /api/cart/items/{bookId}` and `DELETE /api/cart/items/{bookId}`. The authenticated principal determines cart ownership. Requests identify books by ID and never pass a user ID or client-calculated price.

`CartService` creates a cart when its owner first adds a book. An empty cart response requires no database write. Each cart mutation runs in one transaction and locks the owner's database row, preventing concurrent additions from creating duplicate carts or losing quantity updates. `CartRepository` fetches the cart's items and their books together. Removing an item deletes its persisted row through JPA orphan removal.

Quantities must be positive integers. Adding a book already in the cart increases the existing quantity, while updating an item replaces the quantity. `CartItem` calculates its subtotal from the current catalog price and `Cart` sums the subtotals using `BigDecimal`. Within the service transaction, `CartMapper` maps these values to `CartResponse` and `CartItemResponse`.

Add and update operations return the updated cart. Removal returns HTTP 204, and the client can retrieve the updated cart with a GET request. Missing books and cart items return HTTP 404.

### Checkout and orders

`OrderController` accepts `POST /api/orders` to place an order from the authenticated user's cart. It returns HTTP 201, a Location header pointing to `GET /api/orders/{orderId}`, and an `OrderResponse` containing the ID, creation time, line items and monetary total. Only the order owner can retrieve it. Order IDs that do not belong to the caller return HTTP 404.

`OrderService` locks the same owner row used by cart mutations, loads the cart and rejects empty carts with HTTP 400. It copies each cart item into a persistent `OrderItem` snapshot and calculates the order total from unit prices and quantities using `BigDecimal`. Saving the order and clearing the cart occur within a single transaction. Concurrent checkout requests for the same cart can create only one order.

An order item keeps a copy of the catalog details and price at checkout. It stores the original book ID as a value, so changes to the catalog and book removal do not alter historical order summaries. Order retrieval loads the saved items alongside their order. `OrderMapper` reads the saved snapshot within the read-only transaction.

### API conventions

- Represent resources using JSON response DTOs.
- Prefer plural resource names and HTTP methods that express the operation. Keep authentication actions under `/api/auth` and user resources under `/api/users`.
- Keep prices as `BigDecimal` in the API.
- Use appropriate HTTP status codes and validate incoming request payloads.
- Public requests can read the book catalog, register and log in. User-specific resources require a valid bearer token.
- `ApiExceptionHandler` maps invalid request fields, invalid cart quantities and empty checkout to HTTP 400, missing resources to HTTP 404, duplicate emails to HTTP 409, and invalid credentials to HTTP 401 ProblemDetail responses. Spring MVC request-body and method-parameter validation return field errors. Spring Security rejects missing or invalid bearer tokens in its filter chain with HTTP 401.

## Client integration

The API exposes JSON endpoints under `/api`. The development proxy can forward bearer authorization headers to the backend. Business rules, ownership checks, and monetary calculations belong in the API.

## Testing

- Spring Boot context test verifies application startup.
- MockMvc integration tests verify catalog JSON, public access, empty results and protected routes. Authentication tests exercise account persistence, validation, duplicate registration, invalid credentials, JWT issuance and lifetime, independent bearer requests, invalid, expired and tampered tokens, and absence of server-side authentication sessions.
- Cart integration tests cover empty carts, adding, incrementing, updating, removing, totals, input validation, missing resources, user isolation, authenticated access, concurrent additions and quantity overflow.
- Order integration tests cover checkout totals, saved order retrieval, cart clearing, price and book-detail snapshots, authentication, ownership, identifier validation, empty-cart rejection and concurrent checkout.
- JPA tests exercise database persistence using H2.
