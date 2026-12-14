package com.textrefiner.authservice.service;

import com.textrefiner.authservice.domain.User;
import com.textrefiner.authservice.dto.AuthResponse;
import com.textrefiner.authservice.dto.LoginRequest;
import com.textrefiner.authservice.dto.SignupRequest;
import com.textrefiner.authservice.dto.TokenResponse;
import com.textrefiner.authservice.exception.AuthFailedException;
import com.textrefiner.authservice.exception.DuplicateEmailException;
import com.textrefiner.authservice.repository.UserRepository;
import com.textrefiner.authservice.security.JwtProvider;
import com.textrefiner.authservice.security.TokenHasher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 로그인/재발급/로그아웃 단위 테스트. DB/Eureka 없이 실행된다. */
class AuthServiceTest {

    private static final String EMAIL = "me@example.com";
    private static final String PASSWORD = "Passw0rd!123";

    private final UserRepository repository = mock(UserRepository.class);
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final JwtProvider jwtProvider = new JwtProvider("abcdefghijklmnopqrstuvwxyz012345", 3_600_000L);
    private final AuthService service = new AuthService(repository, encoder, jwtProvider);

    private User user() {
        User user = User.builder().email(EMAIL).password(encoder.encode(PASSWORD)).role("ROLE_USER").build();
        when(repository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        return user;
    }

    @Test
    @DisplayName("없는 이메일과 틀린 비밀번호는 같은 메시지로 거절한다")
    void loginFailuresAreIndistinguishable() {
        user();
        when(repository.findByEmail("none@example.com")).thenReturn(Optional.empty());
        String expected = AuthFailedException.invalidCredentials().getMessage();

        assertThatThrownBy(() -> service.login(new LoginRequest("none@example.com", PASSWORD)))
                .isInstanceOf(AuthFailedException.class).hasMessage(expected);
        assertThatThrownBy(() -> service.login(new LoginRequest(EMAIL, "wrong-password")))
                .isInstanceOf(AuthFailedException.class).hasMessage(expected);
    }

    @Test
    @DisplayName("로그인하면 refresh 토큰은 원문이 아니라 해시로 저장된다")
    void loginStoresOnlyHash() throws Exception {
        User user = user();

        AuthResponse response = service.login(new LoginRequest(EMAIL, PASSWORD));

        var field = User.class.getDeclaredField("refreshTokenHash");
        field.setAccessible(true);
        assertThat(field.get(user))
                .isEqualTo(TokenHasher.sha256(response.getRefreshToken()))
                .isNotEqualTo(response.getRefreshToken());
    }

    @Test
    @DisplayName("재발급하면 refresh 토큰이 새 값으로 교체된다")
    void refreshRotatesToken() {
        user();
        String old = jwtProvider.createRefreshToken(EMAIL);
        when(repository.rotateRefreshTokenHash(eq(EMAIL), eq(TokenHasher.sha256(old)), anyString())).thenReturn(1);

        TokenResponse response = service.refresh(old);

        assertThat(response.refreshToken()).isNotEqualTo(old);
        assertThat(jwtProvider.validateRefreshToken(response.refreshToken())).isTrue();
        assertThat(jwtProvider.validateAccessToken(response.accessToken())).isTrue();
        verify(repository).rotateRefreshTokenHash(
                EMAIL, TokenHasher.sha256(old), TokenHasher.sha256(response.refreshToken()));
    }

    @Test
    @DisplayName("이미 사용했거나 폐기한 refresh 토큰(해시 불일치)은 거절한다")
    void reusedRefreshTokenIsRejected() {
        user();
        when(repository.rotateRefreshTokenHash(anyString(), anyString(), anyString())).thenReturn(0);

        assertThatThrownBy(() -> service.refresh(jwtProvider.createRefreshToken(EMAIL)))
                .isInstanceOf(AuthFailedException.class);
    }

    @Test
    @DisplayName("access 토큰으로는 재발급할 수 없다")
    void accessTokenCannotRefresh() {
        assertThatThrownBy(() -> service.refresh(jwtProvider.createAccessToken(EMAIL, "ROLE_USER")))
                .isInstanceOf(AuthFailedException.class);
    }

    @Test
    @DisplayName("로그아웃은 현재 토큰의 해시를 지우고, 잘못된 토큰이면 아무 일도 하지 않는다")
    void logoutClearsStoredHash() {
        String token = jwtProvider.createRefreshToken(EMAIL);

        service.logout(token);
        service.logout("garbage");

        verify(repository).rotateRefreshTokenHash(eq(EMAIL), eq(TokenHasher.sha256(token)), isNull());
    }

    @Test
    @DisplayName("중복 가입은 사전 확인과 unique 제약 충돌 모두 DuplicateEmailException이다")
    void duplicateSignup() {
        SignupRequest request = new SignupRequest(EMAIL, PASSWORD);
        when(repository.existsByEmail(EMAIL)).thenReturn(true);
        assertThatThrownBy(() -> service.signup(request)).isInstanceOf(DuplicateEmailException.class);
        verify(repository, never()).saveAndFlush(any());

        when(repository.existsByEmail(EMAIL)).thenReturn(false);
        when(repository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("unique"));
        assertThatThrownBy(() -> service.signup(request)).isInstanceOf(DuplicateEmailException.class);
    }
}
