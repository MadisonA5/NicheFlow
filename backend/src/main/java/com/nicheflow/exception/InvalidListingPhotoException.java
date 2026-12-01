package com.nicheflow.exception;

public class InvalidListingPhotoException extends RuntimeException {

    public InvalidListingPhotoException(String message) {
        super(message);
    }

    public InvalidListingPhotoException(String message, Throwable cause) {
        super(message, cause);
    }
}
