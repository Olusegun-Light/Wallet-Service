package com.olusegunlight.wallet.auth.dto;

public record TokenResponse(String accessToken, String tokenType, long expiresIn, String refreshToken) {
}
