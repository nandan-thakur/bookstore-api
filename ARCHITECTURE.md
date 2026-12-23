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

The API provides a public book catalog and account registration and authentication.

## Backend

Base package: `com.nandanthakur.bookstore`.

| Package | Responsibility |
| --- | --- |
| `controller` | HTTP routing and request/response handling. |
| `service` | Business rules and transaction boundaries. |
| `repository` | Data access using Spring Data JPA. |
| `entity` | Persistent domain models. |
| `dto` | Typed REST request and response payloads. |
| `config` | Application and security configuration. |
| `security` | Application authentication support. |
| `exception` | Shared API exception handling. |

### Catalog request flow

`GET /api/books` passes through `SecurityConfig`, which permits public catalog reads. `BookController` delegates to `BookService`, which reads books through `BookRepository` and maps entities to `BookResponse` DTOs. Results are sorted by book ID.

### Persistence

`Book` maps to the `books` table with a generated ID, title, author and decimal price. `UserAccount` maps to `user_accounts` with a generated ID, unique normalized email and password hash. Hibernate creates the schema and `data.sql` inserts sample books after initialization. The H2 database is recreated when the application restarts. The H2 web console is disabled.

### Authentication

Registration validates the request DTO and uses `AuthService` to store a lowercase email and a salted PBKDF2 password hash. A database uniqueness constraint prevents duplicate email addresses, including concurrent registration attempts. `UserResponse` contains only the account ID and email.

Login uses Spring Security's `AuthenticationManager` and `BookstoreUserDetailsService` to authenticate against stored accounts. On success, `JwtService` creates a signed JWT with the normalized email as its subject, the `bookstore-api` issuer, an issuance time and a one-hour expiration. `LoginResponse` contains the access token and `UserResponse`.

`SecurityConfig` generates a fresh 256-bit HMAC signing key on startup. Spring Security's [OAuth2 Resource Server JWT support](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html) validates HS256 signatures, issuer and expiration on protected requests. The key and database contents share the application's in-memory lifetime.

Authentication is stateless. The client sends `Authorization: Bearer <token>` with each protected request. Spring Security constructs the authenticated principal for that request. HTTP session creation, logout filters and CSRF protection are disabled for this bearer-only API. `AuthController` handles registration and login. `UserController` exposes `GET /api/users/me` and uses the authenticated email to retrieve the current account. The `me` path segment is an alias for the signed-in user.

Sign out is handled by clearing the token and authentication state on the client. Issued access tokens expire naturally and become invalid on API restart. Clients sign in again after expiration.

### API conventions

- Represent resources using JSON response DTOs.
- Prefer plural resource names and HTTP methods that express the operation. Keep authentication actions under `/api/auth` and user resources under `/api/users`.
- Keep prices as `BigDecimal` in the API.
- Use appropriate HTTP status codes and validate incoming request payloads.
- Public requests can read the book catalog, register and log in. User-specific resources require a valid bearer token.
- `ApiExceptionHandler` maps invalid request fields, duplicate emails and invalid credentials to HTTP 400, 409 and 401 ProblemDetail responses. Spring Security rejects missing or invalid bearer tokens in its filter chain with HTTP 401.

## Client integration

The API exposes JSON endpoints under `/api`. The development proxy can forward bearer authorization headers to the backend. Business rules, ownership checks, and monetary calculations belong in the API.

## Testing

- Spring Boot context test verifies application startup.
- MockMvc integration tests verify catalog JSON, public access, empty results and protected routes. Authentication tests exercise account persistence, validation, duplicate registration, invalid credentials, JWT issuance and lifetime, independent bearer requests, invalid, expired and tampered tokens, and absence of server-side authentication sessions.
- JPA tests exercise database persistence using H2.
