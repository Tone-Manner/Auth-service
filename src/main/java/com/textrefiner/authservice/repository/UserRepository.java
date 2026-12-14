package com.textrefiner.authservice.repository;

import com.textrefiner.authservice.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    // 이메일로 유저 정보 찾기 (로그인 시 사용)
    Optional<User> findByEmail(String email);

    // 이메일 중복 가입 확인용 (회원가입 시 사용)
    boolean existsByEmail(String email);

    // 현재 해시가 일치할 때만 교체(폐기는 newHash=null). 반환값은 갱신된 행 수
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update User u set u.refreshTokenHash = :newHash where u.email = :email and u.refreshTokenHash = :oldHash")
    int rotateRefreshTokenHash(@Param("email") String email,
                               @Param("oldHash") String oldHash,
                               @Param("newHash") String newHash);
}