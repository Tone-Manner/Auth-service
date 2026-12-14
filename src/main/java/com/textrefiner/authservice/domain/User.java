package com.textrefiner.authservice.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "users") // MySQL 의 users 테이블과 매핑
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // 기본 생성자 접근 제어 (안전성 확보)
@EntityListeners(AuditingEntityListener.class) // 생성일/수정일 자동 관리를 위한 리스너
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String password;

    @Column(nullable = false, length = 50)
    private String role;

    @CreatedDate
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // 객체 생성을 안전하게 하기 위한 Builder 패턴 적용
    @Builder
    public User(String email, String password, String role) {
        this.email = email;
        this.password = password;
        this.role = role != null ? role : "ROLE_USER"; // 기본값 설정
    }

    // refresh 토큰의 SHA-256 해시(원문은 저장하지 않음). 기존 refresh_token 컬럼을 그대로 사용한다
    @Column(name = "refresh_token", length = 500)
    private String refreshTokenHash;

    public void updateRefreshTokenHash(String refreshTokenHash) {
        this.refreshTokenHash = refreshTokenHash;
    }
}