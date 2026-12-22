package com.invigi.dto;

public record LoginResponse(String token, String tokenType, long expiresInMinutes, UserResponse user) {
}
