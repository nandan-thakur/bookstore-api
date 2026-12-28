# Online Bookstore API

A Java 17 Spring Boot REST API for the online bookstore. The API provides a public book catalog, account registration, JWT authentication, shopping cart and checkout for the separate `bookstore-web` React application.

## Project layout

- `src/main/java/` — Spring Boot application, controllers, services and persistence.
- `src/main/resources/` — application configuration and sample database contents.
- `src/test/java/` — backend integration and persistence tests.
- [ARCHITECTURE.md](ARCHITECTURE.md) — application design and API conventions.
- [AGENTS.md](AGENTS.md) — development guidelines.

## Prerequisites

- Java 17.
- Maven is available through the included Maven Wrapper.

## Run locally

Open a terminal at the `bookstore-api` repository root and start the API.

```powershell
.\mvnw.cmd spring-boot:run
```

The API listens on `http://localhost:8080`. H2 creates the schema and loads the 20 sample books on startup.

For direct browser requests to `/api/**`, CORS allows one frontend origin. The default is `http://localhost:5173`. Set `FRONTEND_ORIGIN` before starting the API if the frontend runs elsewhere. Use the exact scheme, host and port without a path or wildcard. The React development server can continue to proxy `/api` requests.

> **Important (in-memory database):** All registered user accounts, shopping carts, and completed orders are stored in memory only. Every time the backend restarts, all runtime data is lost and only the 20 sample books from `data.sql` are reloaded. The HS256 JWT signing key is loaded from `app.jwt.secret` (override `JWT_SECRET` in production; a local-development fallback is configured in `application.yaml`).

Interactive API documentation (Swagger UI) is available at `http://localhost:8080/swagger-ui.html` (OpenAPI spec at `/v3/api-docs`).

On macOS or Linux, use `./mvnw` in place of `.\mvnw.cmd`.

## API

| Method | Endpoint | Access | Success |
| --- | --- | --- | --- |
| GET | `/api/books` | Public | 200 — paginated books (`page`, `size`, default `0` and `9`) with `items`, `page`, `size`, `totalItems`, `totalPages`, `hasNext` and `hasPrevious` |
| POST | `/api/auth/register` | Public | 201 — new account ID and email |
| POST | `/api/auth/login` | Public | 200 — JWT access token and user |
| GET | `/api/users/me` | Bearer token | 200 — current user ID and email |
| GET | `/api/cart` | Bearer token | 200 — cart items and total |
| POST | `/api/cart/items` | Bearer token | 200 — cart after adding a book or increasing its quantity |
| PUT | `/api/cart/items/{bookId}` | Bearer token | 200 — cart after replacing an item's quantity |
| DELETE | `/api/cart/items/{bookId}` | Bearer token | 204 — item removed |
| POST | `/api/orders` | Bearer token | 201 — order confirmation and Location header |
| GET | `/api/orders` | Bearer token | 200 — the user's saved orders, newest first |
| GET | `/api/orders/{orderId}` | Bearer token | 200 — the user's saved order summary |
| GET | `/swagger-ui.html` | Public | 200 — Swagger UI (`springdoc-openapi` `3.3.0`) |

Example:

```powershell
Invoke-RestMethod http://localhost:8080/api/books
```

### Register and sign in

Registration and login accept JSON with `email` and `password`. Use a valid email and a password between 8 and 128 characters for registration. Login returns an `accessToken` and a `user` object containing the account ID and email. Send the access token in the `Authorization: Bearer <token>` header on protected requests.

```powershell
$api = 'http://localhost:8080/api'
$credentials = @{
    email = 'reader@example.com'
    password = 'example-password'
} | ConvertTo-Json

Invoke-RestMethod "$api/auth/register" -Method Post -ContentType 'application/json' -Body $credentials
$login = Invoke-RestMethod "$api/auth/login" -Method Post -ContentType 'application/json' -Body $credentials
$headers = @{ Authorization = "Bearer $($login.accessToken)" }
Invoke-RestMethod "$api/users/me" -Headers $headers
```

Access tokens expire after one hour. When a token expires, sign in again.

### Manage the shopping cart

Each signed-in user has their own cart. An account starts with an empty cart. Add a book with its `bookId` and a positive integer `quantity` (maximum **10** copies per book). Adding the same book again increases its existing quantity up to the limit. Updating an item sets its quantity explicitly. The API calculates item subtotals and the cart total using the catalog prices.

Use the authorization headers from the login example:

```powershell
$books = Invoke-RestMethod "$api/books"
$bookId = $books[0].id

Invoke-RestMethod "$api/cart" -Headers $headers
$addItem = @{ bookId = $bookId; quantity = 2 } | ConvertTo-Json
Invoke-RestMethod "$api/cart/items" -Method Post -Headers $headers -ContentType 'application/json' -Body $addItem

$updateItem = @{ quantity = 3 } | ConvertTo-Json
Invoke-RestMethod "$api/cart/items/$bookId" -Method Put -Headers $headers -ContentType 'application/json' -Body $updateItem

Invoke-RestMethod "$api/cart/items/$bookId" -Method Delete -Headers $headers
Invoke-RestMethod "$api/cart" -Headers $headers
```

### Place an order

Checkout creates an order from the signed-in user's current cart. The request needs only the bearer token. The response contains an order ID, creation time, items, quantities, unit prices, subtotals and total. The cart is cleared when the order is saved. The stored order can be retrieved again using its ID.

Continuing from the cart example:

```powershell
Invoke-RestMethod "$api/cart/items" -Method Post -Headers $headers -ContentType 'application/json' -Body $addItem
$order = Invoke-RestMethod "$api/orders" -Method Post -Headers $headers
Invoke-RestMethod "$api/orders/$($order.id)" -Headers $headers
Invoke-RestMethod "$api/cart" -Headers $headers
```

Checkout with an empty cart returns HTTP 400. Order retrieval is restricted to the authenticated owner.

### Sign out

Sign out by clearing the access token on the client. Previously issued tokens remain valid until expiration or an API restart.

```powershell
$headers = @{}
$login = $null
```

The API returns `400` for invalid input or empty checkout, `401` for invalid credentials or missing, invalid or expired access tokens, `404` for a missing book, cart item or order, and `409` for a duplicate email address. Field validation responses include an `errors` object keyed by field name.

## Run checks

From the repository root:

```powershell
.\mvnw.cmd verify
```
