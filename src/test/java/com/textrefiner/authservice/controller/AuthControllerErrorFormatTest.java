package com.textrefiner.authservice.controller;

import com.textrefiner.authservice.exception.AuthFailedException;
import com.textrefiner.authservice.exception.GlobalExceptionHandler;
import com.textrefiner.authservice.service.AuthService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 입력 검증과 {status, message} 에러 형식 테스트. */
class AuthControllerErrorFormatTest {

    private final AuthService authService = mock(AuthService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new AuthController(authService))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    private void expect(String path, String body, int expectedStatus) throws Exception {
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.status").value(expectedStatus))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    @DisplayName("잘못된 JSON과 검증 실패는 400이며 서비스까지 도달하지 않는다")
    void invalidRequestsAre400() throws Exception {
        expect("/api/v1/auth/signup", "{\"email\": 123", 400);
        expect("/api/v1/auth/signup", "{\"email\":\"not-an-email\",\"password\":\"Passw0rd!123\"}", 400);
        expect("/api/v1/auth/signup", "{\"email\":\"a@example.com\",\"password\":\"short\"}", 400);
        // 한글 30자 = 90바이트로 BCrypt 한계(72바이트) 초과
        expect("/api/v1/auth/signup", "{\"email\":\"a@example.com\",\"password\":\"" + "가".repeat(30) + "\"}", 400);
        expect("/api/v1/auth/login", "{}", 400);
        expect("/api/v1/auth/refresh", "{\"refreshToken\":\"\"}", 400);
        verifyNoInteractions(authService);
    }

    @Test
    @DisplayName("인증 실패는 401, 예상하지 못한 오류는 내부 메시지를 숨긴 500이다")
    void serviceErrors() throws Exception {
        when(authService.login(any())).thenThrow(AuthFailedException.invalidCredentials());
        expect("/api/v1/auth/login", "{\"email\":\"a@example.com\",\"password\":\"x\"}", 401);

        when(authService.refresh(any())).thenThrow(new IllegalStateException("SQL syntax near secret_table"));
        mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"abc\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("서버 내부 오류가 발생했습니다."));
    }
}
