package com.nicheflow.exception;

public class PasswordResetUnavailableException extends RuntimeException {

    public PasswordResetUnavailableException() {
        super("Password reset email is not configured.");
    }
}
