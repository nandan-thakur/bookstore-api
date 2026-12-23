# Online Bookstore API

A Java 17 Spring Boot REST API for the online bookstore. The API provides a public book catalog and account registration and authentication for the separate `bookstore-web` React application.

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

The API listens on `http://localhost:8080`. H2 creates the schema and loads the sample books on startup. Books and registered accounts are stored in memory. The JWT signing key is generated on startup, so restarting the API also invalidates previous access tokens.

On macOS or Linux, use `./mvnw` in place of `.\mvnw.cmd`.

## API

| Method | Endpoint | Access | Success |
| --- | --- | --- | --- |
| GET | `/api/books` | Public | 200 — available books with ID, title, author and price |
| POST | `/api/auth/register` | Public | 201 — new account ID and email |
| POST | `/api/auth/login` | Public | 200 — JWT access token and user |
| GET | `/api/users/me` | Bearer token | 200 — current user ID and email |

Example:

```powershell
Invoke-RestMethod http://localhost:8080/api/books
```

### Register, sign in and sign out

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

$headers = @{}
$login = $null
```

Access tokens expire after one hour. Sign out by clearing the access token on the client. Previously issued tokens remain valid until expiration or an API restart. When a token expires, sign in again.

The API returns `400` for invalid input, `401` for invalid credentials or missing, invalid or expired access tokens and `409` for a duplicate email address. Error responses for validation include an `errors` object keyed by field name.

## Run checks

From the repository root:

```powershell
.\mvnw.cmd test
```
