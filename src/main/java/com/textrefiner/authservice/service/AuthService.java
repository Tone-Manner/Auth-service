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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    // 없는 이메일로 로그인해도 비밀번호 비교 시간이 같도록 만들어 두는 더미 해시
    private final String dummyPasswordHash;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtProvider jwtProvider) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtProvider = jwtProvider;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    // 1. 회원가입 로직
    @Transactional
    public void signup(SignupRequest request) {
        // 이미 존재하는 이메일인지 확인
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateEmailException();
        }

        // 비밀번호 암호화 후 User 객체 생성 및 저장
        User user = User.builder()
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword())) // 암호화 적용!
                .role("ROLE_USER")
                .build();

        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // 동시에 같은 이메일로 가입한 경우 unique 제약에 걸린다
            throw new DuplicateEmailException();
        }
    }

    // 2. 로그인 로직
    @Transactional
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmail()).orElse(null);
        String passwordHash = user != null ? user.getPassword() : dummyPasswordHash;

        // 비밀번호 일치 여부 확인 (없는 이메일도 같은 비용으로 비교한 뒤 같은 오류를 낸다)
        if (!passwordEncoder.matches(request.getPassword(), passwordHash) || user == null) {
            throw AuthFailedException.invalidCredentials();
        }

        // 인증 성공 시 Access Token 과 Refresh Token 발급
        String accessToken = jwtProvider.createAccessToken(user.getEmail(), user.getRole());
        String refreshToken = jwtProvider.createRefreshToken(user.getEmail());

        // DB에는 refresh 토큰의 해시만 저장한다
        user.updateRefreshTokenHash(TokenHasher.sha256(refreshToken));

        // 클라이언트에게 토큰(2개)과 유저 정보, 권한(role)을 모두 반환
        return new AuthResponse(accessToken, refreshToken, user.getEmail(), user.getRole());
    }

    // 3. 토큰 재발급 로직: access 토큰을 발급하고 refresh 토큰을 교체(회전)한다
    @Transactional
    public TokenResponse refresh(String refreshToken) {
        if (!jwtProvider.validateRefreshToken(refreshToken)) {
            throw AuthFailedException.invalidRefreshToken();
        }

        String email = jwtProvider.getEmailFromToken(refreshToken);
        User user = userRepository.findByEmail(email)
                .orElseThrow(AuthFailedException::invalidRefreshToken);

        String newRefreshToken = jwtProvider.createRefreshToken(email);
        // 저장된 해시가 보낸 토큰과 같을 때만 교체한다. 이미 사용/폐기된 토큰이나 동시 재사용은 0건이 된다
        int rotated = userRepository.rotateRefreshTokenHash(
                email, TokenHasher.sha256(refreshToken), TokenHasher.sha256(newRefreshToken));
        if (rotated != 1) {
            throw AuthFailedException.invalidRefreshToken();
        }

        return new TokenResponse(jwtProvider.createAccessToken(email, user.getRole()), newRefreshToken);
    }

    // 4. 로그아웃: 보낸 토큰이 현재 저장된 토큰일 때만 폐기한다. 그 외에는 아무 일도 하지 않는다(멱등)
    @Transactional
    public void logout(String refreshToken) {
        if (!jwtProvider.validateRefreshToken(refreshToken)) {
            return;
        }
        userRepository.rotateRefreshTokenHash(
                jwtProvider.getEmailFromToken(refreshToken), TokenHasher.sha256(refreshToken), null);
    }
}
