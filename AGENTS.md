# Bookstore API Development Guidelines

## Project

- This repository contains the Java 17 Spring Boot REST API, Spring Data JPA, Spring Security and H2.
- Read [ARCHITECTURE.md](ARCHITECTURE.md) for the application's design and [README.md](README.md) for setup and commands.

## Backend

- Group Java classes by technical responsibility: `controller`, `service`, `repository`, `entity`, `dto`, `config`, `security` and `exception`.
- Apply the `java-springboot` skill to Spring Boot changes, using its relevant references and respecting the agreed package-by-layer layout.
- Keep controllers focused on HTTP concerns. Put business rules and transaction boundaries in services and database access in repositories.
- Prefer plural nouns for REST resources and meaningful HTTP methods. Keep authentication actions in `AuthController` and user-resource endpoints in `UserController`. Use `/api/users/me` for the signed-in user's resource.
- Use request and response DTOs for API contracts. Apply Jakarta Bean Validation at request boundaries.
- Use `BigDecimal` for prices and monetary calculations.
- Keep the H2 in-memory database and seed data simple.
- Use stateless JWT bearer authentication and Spring Security's Resource Server validation. Keep password hashes out of API responses and access tokens.
- Require an `Authorization: Bearer <token>` header on protected requests. Keep the catalog, registration and login accessible without authentication. Use the authenticated principal to identify the owner of user-specific resources.
- Keep authentication bearer-only. Generate the signing key at startup and issue one-hour tokens. Sign-out is handled by discarding the token on the client.
- Derive cart ownership from the authenticated principal. Use transaction boundaries and the owner's row lock for cart mutations, and calculate item subtotals and totals from stored book prices.
- Use the same owner's row lock during checkout. Persist orders with item snapshots and clear the cart in one transaction. Restrict order retrieval to its owner.
- Use consistent HTTP statuses and `ProblemDetail` for application errors and field validation.
- Use constructor injection and the Spring Boot managed dependencies.
- Write JUnit 5 tests before behavior changes. Use MockMvc for API contracts and JPA tests for persistence.

## Workflow

- Follow red, green and refactor for application behavior changes.
- Keep changes focused and run Maven Wrapper `verify` before committing.
- Keep README.md, ARCHITECTURE.md and AGENTS.md accurate as capabilities and conventions evolve.
- Make small descriptive commits in this repository.
