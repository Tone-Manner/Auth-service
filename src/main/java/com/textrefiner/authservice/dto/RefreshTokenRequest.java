package com.textrefiner.authservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 토큰 재발급/로그아웃 요청 */
public record RefreshTokenRequest(
        @NotBlank(message = "refreshToken을 입력해주세요.")
        @Size(max = 1000, message = "refreshToken이 너무 깁니다.")
        String refreshToken) {
}
