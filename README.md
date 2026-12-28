# Online Bookstore API

A Java 17 and Spring Boot REST API for the [React bookstore](https://github.com/nandan-thakur/bookstore-web). Visitors can browse the catalog. Registered users can manage a cart, check out and review their orders.

## Run locally

Install JDK 17 and run the commands below from the repository root. The project includes the Maven wrapper and an in-memory H2 database.

| Task | Windows PowerShell | macOS / Linux |
| --- | --- | --- |
| Start the API | `.\mvnw.cmd spring-boot:run` | `./mvnw spring-boot:run` |
| Build and run tests | `.\mvnw.cmd clean verify` | `./mvnw clean verify` |

Open [the catalog](http://localhost:8080/api/books) to check that the API is running. [Swagger UI](http://localhost:8080/swagger-ui.html) lists the request and response schemas. The [OpenAPI specification](http://localhost:8080/v3/api-docs) is also available as JSON.

**Restarting the API clears all accounts, carts and orders.** H2 loads 20 sample books with 50 copies each from `src/main/resources/data.sql` on startup.

## API reference

All paths below start with `/api`. The catalog, registration and login are public. Other requests require `Authorization: Bearer <accessToken>`. Tokens expire after one hour. Sign in again to get a new token.

| Method | Path | Successful response |
| --- | --- | --- |
| GET | `/books?page=0&size=9` | 200 · Books and pagination details |
| POST | `/auth/register` | 201 · Account ID and email |
| POST | `/auth/login` | 200 · Access token and user |
| GET | `/users/me` | 200 · Signed-in user |
| GET | `/cart` | 200 · Cart items and total |
| POST | `/cart/items` | 200 · Cart after adding copies |
| PUT | `/cart/items/{bookId}` | 200 · Cart after replacing the quantity |
| DELETE | `/cart/items/{bookId}` | 204 · Item removed, no response body |
| POST | `/orders` | 201 · Saved order and a `Location` header. Requires `Idempotency-Key` |
| GET | `/orders?page=0&size=10` | 200 · Your orders, newest first |
| GET | `/orders/{orderId}` | 200 · Your saved order summary |

Catalog and order history pages start at zero. The default page size is 9 books or 10 orders. Both endpoints accept sizes from 1 to 100 and return `items`, `page`, `size`, `totalItems`, `totalPages`, `hasNext` and `hasPrevious`. Each entry in the order history contains the complete order, including its own list of line items.

## Try checkout in PowerShell

Keep the API running and use a second PowerShell terminal. Run the examples in order. If the account already exists, skip the registration request. Registration requires a valid email and a password of 8–128 characters.

### Register and sign in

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

### Add a book and change the quantity

Adding the same book again increases its quantity. A PUT request sets the new quantity directly. Each book is limited to 10 copies.

```powershell
$books = Invoke-RestMethod "$api/books"
$bookId = $books.items[0].id
$item = @{ bookId = $bookId; quantity = 2 } | ConvertTo-Json
Invoke-RestMethod "$api/cart/items" -Method Post -Headers $headers -ContentType 'application/json' -Body $item
Invoke-RestMethod "$api/cart/items/$bookId" -Method Put -Headers $headers -ContentType 'application/json' -Body '{"quantity":3}'
Invoke-RestMethod "$api/cart" -Headers $headers
```

The cart should now contain three copies. To remove the book instead, run `Invoke-RestMethod "$api/cart/items/$bookId" -Method Delete -Headers $headers`. Add it again before checking out.

### Place and retrieve the order

Generate a UUID for each new checkout. If the response is lost, retry the POST with the **same** header. A successful retry returns the original order and `Location` with status `201`, even if the cart is empty or contains new items.

```powershell
$checkoutHeaders = $headers + @{ 'Idempotency-Key' = [guid]::NewGuid().ToString() }
$order = Invoke-RestMethod "$api/orders" -Method Post -Headers $checkoutHeaders
Invoke-RestMethod "$api/orders/$($order.id)" -Headers $headers
$history = Invoke-RestMethod "$api/orders?page=0&size=10" -Headers $headers
$history.items
Invoke-RestMethod "$api/cart" -Headers $headers
```

The final request should show an empty cart. Checkout deducts stock, saves the order with its key and clears the cart in one transaction. Keys are scoped to the signed-in account and last as long as the saved order in H2. The order keeps the book details and prices from checkout, even if the catalog changes later.

Adding books to a cart does not reserve stock. Checkout locks the selected books in ID order. If any book has too few copies, the API returns `409` with `bookId` and `availableQuantity`. The cart and all stock counts stay unchanged. Reduce the quantity or remove the book before retrying.

## Configuration and troubleshooting

- `FRONTEND_ORIGIN` defaults to `http://localhost:5173`. Set it to the exact frontend origin if the browser calls the API directly from another address. The React development server can proxy `/api` to port 8080.
- `JWT_SECRET` has a local development default. For other environments, supply a Base64-encoded key that decodes to at least 32 bytes.
- Check the response's `detail` field when a request fails. Validation errors can also include an `errors` object keyed by field name.

| Status | Common cause |
| --- | --- |
| 400 | Invalid input, missing or malformed checkout key, quantity outside 1–10 or empty cart on a new checkout |
| 401 | Invalid credentials or a missing, invalid or expired token |
| 404 | Unknown book, missing cart item or order unavailable to the caller |
| 409 | Email already registered or insufficient stock at checkout |
