package com.textrefiner.authservice.exception;

/** 로그인 실패 또는 유효하지 않은 refresh 토큰. 401로 응답한다. */
public class AuthFailedException extends RuntimeException {

    private AuthFailedException(String message) {
        super(message);
    }

    // 계정 존재 여부가 드러나지 않도록 "없는 이메일"과 "틀린 비밀번호"를 같은 메시지로 응답한다
    public static AuthFailedException invalidCredentials() {
        return new AuthFailedException("이메일 또는 비밀번호가 올바르지 않습니다.");
    }

    public static AuthFailedException invalidRefreshToken() {
        return new AuthFailedException("유효하지 않은 refresh 토큰입니다. 다시 로그인해주세요.");
    }
}
