package com.textrefiner.authservice.dto;

/** 재발급 응답. refresh 토큰은 재발급할 때마다 교체되므로 클라이언트는 새 값을 저장해야 한다. */
public record TokenResponse(String accessToken, String refreshToken) {
}
