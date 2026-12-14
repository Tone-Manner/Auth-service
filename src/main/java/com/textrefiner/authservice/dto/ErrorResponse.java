package com.textrefiner.authservice.dto;

/** 전 서비스 공통 에러 형식 {status, message} */
public record ErrorResponse(int status, String message) {
}
