package com.textrefiner.authservice;

import com.textrefiner.authservice.domain.User;
import com.textrefiner.authservice.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 보안 필터와 refresh 토큰 교체 쿼리를 실제 설정/MySQL로 검증한다. 테스트 데이터는 롤백된다. */
@SpringBootTest(properties = "eureka.client.enabled=false")
@Transactional
class AuthSecurityIntegrationTest {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserRepository repository;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    @DisplayName("형식이 깨진 refresh 토큰은 500이 아니라 401이고, 로그아웃은 204다")
    void malformedTokenInBody() throws Exception {
        String body = "{\"refreshToken\":\"@@@.b.c\"}";

        mvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
        mvc.perform(post("/api/v1/auth/logout").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("형식이 깨진 Authorization 헤더와 없는 경로는 {status, message} 401이다")
    void malformedTokenInHeader() throws Exception {
        mvc.perform(get("/api/v1/auth/nope").header("Authorization", "Bearer @@@.b.c"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    @DisplayName("refresh 해시는 이전 해시가 일치할 때만 교체/폐기된다")
    void rotateRefreshTokenHash() {
        String email = "auth-it-" + UUID.randomUUID() + "@example.com";
        User user = User.builder().email(email).password("x").role("ROLE_USER").build();
        user.updateRefreshTokenHash("old");
        repository.saveAndFlush(user);

        assertThat(repository.rotateRefreshTokenHash(email, "wrong", "new")).isZero();
        assertThat(repository.rotateRefreshTokenHash(email, "old", "new")).isEqualTo(1);
        assertThat(repository.rotateRefreshTokenHash(email, "old", "again")).isZero(); // 재사용
        assertThat(repository.rotateRefreshTokenHash(email, "new", null)).isEqualTo(1); // 로그아웃
        assertThat(repository.rotateRefreshTokenHash(email, "new", "after")).isZero();
    }
}
