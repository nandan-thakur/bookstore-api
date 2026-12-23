package com.nandanthakur.bookstore.dto.auth;

public record LoginResponse(String accessToken, UserResponse user) {
}
