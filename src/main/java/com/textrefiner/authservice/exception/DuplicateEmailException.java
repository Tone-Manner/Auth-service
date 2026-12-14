package com.textrefiner.authservice.exception;

/** 이미 가입된 이메일로 가입을 시도했을 때 발생한다. */
public class DuplicateEmailException extends RuntimeException {
    public DuplicateEmailException() {
        super("이미 가입된 이메일입니다.");
    }
}
