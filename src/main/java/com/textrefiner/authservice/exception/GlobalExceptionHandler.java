package com.textrefiner.authservice.exception;

import com.textrefiner.authservice.dto.ErrorResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@Slf4j
@RestControllerAdvice // 모든 컨트롤러에서 발생하는 예외를 여기서 잡아줍니다.
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(AuthFailedException.class)
    public ResponseEntity<ErrorResponse> handleAuthFailed(AuthFailedException e) {
        return error(HttpStatus.UNAUTHORIZED, e.getMessage());
    }

    @ExceptionHandler(DuplicateEmailException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateEmail(DuplicateEmailException e) {
        return error(HttpStatus.CONFLICT, e.getMessage());
    }

    // 예상하지 못한 오류는 내부 정보를 노출하지 않고 로그로만 남긴다
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception e) {
        log.error("처리하지 못한 예외", e);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "서버 내부 오류가 발생했습니다.");
    }

    // 입력값 검증 실패: 첫 번째 메시지를 전달
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String message = ex.getBindingResult().getAllErrors().get(0).getDefaultMessage();
        return handleExceptionInternal(ex, new ErrorResponse(status.value(), message), headers, status, request);
    }

    // 잘못된 JSON, 헤더 누락, 지원하지 않는 메서드 등 스프링 MVC 표준 예외도 같은 형식으로 응답
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        // 직렬화 실패처럼 부모 클래스가 처리하는 5xx도 원인을 남긴다
        if (status.is5xxServerError()) {
            log.error("처리하지 못한 예외", ex);
        }
        Object response = body instanceof ErrorResponse ? body : new ErrorResponse(status.value(), defaultMessage(status));
        return new ResponseEntity<>(response, headers, status);
    }

    private static String defaultMessage(HttpStatusCode status) {
        return switch (status.value()) {
            case 404 -> "요청하신 주소를 찾을 수 없습니다.";
            case 405 -> "지원하지 않는 요청 방식입니다.";
            case 415 -> "지원하지 않는 Content-Type입니다.";
            default -> status.is4xxClientError() ? "요청 형식이 올바르지 않습니다." : "서버 내부 오류가 발생했습니다.";
        };
    }

    private static ResponseEntity<ErrorResponse> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(status.value(), message));
    }
}
