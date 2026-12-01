/**
 * This program turns auth, listing, booking, and validation failures
 * into HTTP problem details so register, login, LST-01, BK-01, and
 * BK-02 return stable status codes and bodies.
 *
 * File:   GlobalExceptionHandler.java
 * Course: AUCSC 325
 *
 */
package com.nicheflow.exception;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import jakarta.validation.ConstraintViolationException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * handleDuplicateEmail - This function maps a taken email to HTTP
     * 409 so the client can ask the user to pick another address.
     *
     * Parameters:
     * exception - The duplicate-email error from registration
     *
     * Return - A conflict problem detail
     */
    @ExceptionHandler(DuplicateEmailException.class)
    public ProblemDetail handleDuplicateEmail(
            DuplicateEmailException exception) {
        return problem(HttpStatus.CONFLICT, "Email already registered",
                exception.getMessage());
    }

    /**
     * handleInvalidCredentials - This function maps a failed login to
     * HTTP 401 with the shared "invalid email or password" message.
     *
     * Parameters:
     * exception - The failed-login error
     *
     * Return - An unauthorized problem detail
     */
    @ExceptionHandler(InvalidCredentialsException.class)
    public ProblemDetail handleInvalidCredentials(
            InvalidCredentialsException exception) {
        return problem(HttpStatus.UNAUTHORIZED, "Authentication failed",
                exception.getMessage());
    }

    @ExceptionHandler(InvalidPasswordResetTokenException.class)
    public ProblemDetail handleInvalidPasswordResetToken(
            InvalidPasswordResetTokenException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid reset link",
                exception.getMessage());
    }

    @ExceptionHandler(PasswordResetUnavailableException.class)
    public ProblemDetail handlePasswordResetUnavailable(
            PasswordResetUnavailableException exception) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE,
                "Password reset unavailable", exception.getMessage());
    }

    /**
     * handleRoleNotSelfAssignable - This function maps an ADMIN
     * self-registration attempt to HTTP 400.
     *
     * Parameters:
     * exception - The rejected-role error
     *
     * Return - A bad-request problem detail
     */
    @ExceptionHandler(RoleNotSelfAssignableException.class)
    public ProblemDetail handleRoleNotSelfAssignable(
            RoleNotSelfAssignableException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid role",
                exception.getMessage());
    }

    /**
     * handleListingAccessDenied - This function maps a listing
     * privilege or ownership failure to HTTP 403.
     *
     * Parameters:
     * exception - The denied listing write
     *
     * Return - A forbidden problem detail
     */
    @ExceptionHandler(ListingAccessDeniedException.class)
    public ProblemDetail handleListingAccessDenied(
            ListingAccessDeniedException exception) {
        return problem(HttpStatus.FORBIDDEN, "Listing access denied",
                exception.getMessage());
    }

    @ExceptionHandler(InvalidListingPhotoException.class)
    public ProblemDetail handleInvalidListingPhoto(
            InvalidListingPhotoException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid listing photo",
                exception.getMessage());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ProblemDetail handleMaxUploadSizeExceeded(
            MaxUploadSizeExceededException exception) {
        return problem(HttpStatus.PAYLOAD_TOO_LARGE, "Photo too large",
                "Each photo must be 5 MB or smaller.");
    }

    /**
     * handleListingNotFound - This function maps a missing listing id
     * to HTTP 404.
     *
     * Parameters:
     * exception - The missing-listing error
     *
     * Return - A not-found problem detail
     */
    @ExceptionHandler(ListingNotFoundException.class)
    public ProblemDetail handleListingNotFound(
            ListingNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "Listing not found",
                exception.getMessage());
    }

    /**
     * handleBookingConflict - This function maps a lost BK-01 overlap
     * to HTTP 409 so the client can choose another window.
     *
     * Parameters:
     * exception - The overlap error from booking create
     *
     * Return - A conflict problem detail
     */
    @ExceptionHandler(BookingConflictException.class)
    public ProblemDetail handleBookingConflict(
            BookingConflictException exception) {
        return problem(HttpStatus.CONFLICT, "Booking conflict",
                exception.getMessage());
    }

    /**
     * handleBookingAccessDenied - This function maps a non-customer
     * booking create to HTTP 403.
     *
     * Parameters:
     * exception - The denied booking create
     *
     * Return - A forbidden problem detail
     */
    @ExceptionHandler(BookingAccessDeniedException.class)
    public ProblemDetail handleBookingAccessDenied(
            BookingAccessDeniedException exception) {
        return problem(HttpStatus.FORBIDDEN, "Booking access denied",
                exception.getMessage());
    }

    /**
     * handleInvalidBookingTransition - This function maps a refused
     * BK-02 status change to HTTP 400.
     *
     * Parameters:
     * exception - The refused status change
     *
     * Return - A bad-request problem detail
     */
    @ExceptionHandler(InvalidBookingTransitionException.class)
    public ProblemDetail handleInvalidBookingTransition(
            InvalidBookingTransitionException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid booking transition",
                exception.getMessage());
    }

    /**
     * handleBookingNotFound - This function maps a missing booking id
     * to HTTP 404.
     *
     * Parameters:
     * exception - The missing-booking error
     *
     * Return - A not-found problem detail
     */
    @ExceptionHandler(BookingNotFoundException.class)
    public ProblemDetail handleBookingNotFound(
            BookingNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "Booking not found",
                exception.getMessage());
    }

    /**
     * handleInvalidBooking - This function maps a bad window or an
     * unavailable listing to HTTP 400.
     *
     * Parameters:
     * exception - The rejected booking create
     *
     * Return - A bad-request problem detail
     */
    @ExceptionHandler(InvalidBookingException.class)
    public ProblemDetail handleInvalidBooking(
            InvalidBookingException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid booking",
                exception.getMessage());
    }

    /**
     * handleBookingBlackout - This function maps a booking window
     * that falls inside a supplier blackout to HTTP 409.
     *
     * Parameters:
     * exception - The blacked-out booking create
     *
     * Return - A conflict problem detail
     */
    @ExceptionHandler(BookingBlackoutException.class)
    public ProblemDetail handleBookingBlackout(
            BookingBlackoutException exception) {
        return problem(HttpStatus.CONFLICT, "Listing unavailable",
                exception.getMessage());
    }

    /**
     * handleBlackoutConflict - This function maps a blackout that
     * overlaps an existing blackout or booking to HTTP 409.
     *
     * Parameters:
     * exception - The overlap error from blackout create
     *
     * Return - A conflict problem detail
     */
    @ExceptionHandler(BlackoutConflictException.class)
    public ProblemDetail handleBlackoutConflict(
            BlackoutConflictException exception) {
        return problem(HttpStatus.CONFLICT, "Blackout conflict",
                exception.getMessage());
    }

    /**
     * handleInvalidBlackout - This function maps a blackout window
     * that does not move forward to HTTP 400.
     *
     * Parameters:
     * exception - The rejected blackout create
     *
     * Return - A bad-request problem detail
     */
    @ExceptionHandler(InvalidBlackoutException.class)
    public ProblemDetail handleInvalidBlackout(
            InvalidBlackoutException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid blackout",
                exception.getMessage());
    }

    /**
     * handleBlackoutNotFound - This function maps a missing or
     * mismatched blackout id to HTTP 404.
     *
     * Parameters:
     * exception - The missing-blackout error
     *
     * Return - A not-found problem detail
     */
    @ExceptionHandler(BlackoutNotFoundException.class)
    public ProblemDetail handleBlackoutNotFound(
            BlackoutNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "Blackout not found",
                exception.getMessage());
    }

    /**
     * handleInvalidReview - This function maps a bad rating or a
     * review attempted before a booking is completed to HTTP 400.
     *
     * Parameters:
     * exception - The rejected review create
     *
     * Return - A bad-request problem detail
     */
    @ExceptionHandler(InvalidReviewException.class)
    public ProblemDetail handleInvalidReview(
            InvalidReviewException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid review",
                exception.getMessage());
    }

    /**
     * handleReviewAccessDenied - This function maps a review attempt
     * from a caller who is not a party on the booking to HTTP 403.
     *
     * Parameters:
     * exception - The denied review create
     *
     * Return - A forbidden problem detail
     */
    @ExceptionHandler(ReviewAccessDeniedException.class)
    public ProblemDetail handleReviewAccessDenied(
            ReviewAccessDeniedException exception) {
        return problem(HttpStatus.FORBIDDEN, "Review access denied",
                exception.getMessage());
    }

    /**
     * handleReviewConflict - This function maps a second review from
     * the same reviewer on the same booking to HTTP 409.
     *
     * Parameters:
     * exception - The duplicate-review error from review create
     *
     * Return - A conflict problem detail
     */
    @ExceptionHandler(ReviewConflictException.class)
    public ProblemDetail handleReviewConflict(
            ReviewConflictException exception) {
        return problem(HttpStatus.CONFLICT, "Review conflict",
                exception.getMessage());
    }

    /**
     * handleInvalidSearch - This function maps a bad LST-02 price
     * range or page request to HTTP 400.
     *
     * Parameters:
     * exception - The rejected search
     *
     * Return - A bad-request problem detail
     */
    @ExceptionHandler(InvalidSearchException.class)
    public ProblemDetail handleInvalidSearch(
            InvalidSearchException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid search",
                exception.getMessage());
    }

    /**
     * handleValidationFailure - This function maps bean-validation
     * errors to HTTP 400 and attaches the first message per field.
     *
     * Parameters:
     * exception - The Spring validation failure
     *
     * Return - A bad-request problem detail with an errors map
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidationFailure(
            MethodArgumentNotValidException exception) {
        // To collect the first message for each invalid field
        Map<String, String> fieldErrors = collectFieldErrors(exception);

        return validationProblem(fieldErrors);
    }

    /**
     * handleConstraintViolation - This function maps @Min / @DecimalMin
     * failures on path and query params to HTTP 400.
     *
     * Parameters:
     * exception - The method-parameter constraint failure
     *
     * Return - A bad-request problem detail with an errors map
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ProblemDetail handleConstraintViolation(
            ConstraintViolationException exception) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        exception.getConstraintViolations().forEach(violation -> {
            String field = lastPathNode(violation.getPropertyPath()
                    .toString());
            fieldErrors.putIfAbsent(field, violation.getMessage());
        });

        return validationProblem(fieldErrors);
    }

    /**
     * handleHandlerMethodValidation - This function maps Spring's
     * method-validation wrapper to the same 400 body as @Valid.
     *
     * Parameters:
     * exception - The handler method validation failure
     *
     * Return - A bad-request problem detail with an errors map
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ProblemDetail handleHandlerMethodValidation(
            HandlerMethodValidationException exception) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        exception.getParameterValidationResults().forEach(result -> {
            String field = result.getMethodParameter().getParameterName();
            result.getResolvableErrors().forEach(error ->
                    fieldErrors.putIfAbsent(field,
                            error.getDefaultMessage()));
        });

        return validationProblem(fieldErrors);
    }

    /**
     * handleTypeMismatch - This function maps a non-numeric query
     * or path value, such as minPrice=foo, to HTTP 400.
     *
     * Parameters:
     * exception - The failed type conversion
     *
     * Return - A bad-request problem detail with an errors map
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleTypeMismatch(
            MethodArgumentTypeMismatchException exception) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        fieldErrors.put(exception.getName(), "must be a valid number");

        return validationProblem(fieldErrors);
    }

    /**
     * collectFieldErrors - This function copies the first validation
     * message for each field so the client can highlight inputs.
     *
     * Parameters:
     * exception - The Spring validation failure
     *
     * Return - A field-name to message map
     */
    private Map<String, String> collectFieldErrors(
            MethodArgumentNotValidException exception) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors()
                .forEach(error -> fieldErrors.putIfAbsent(error.getField(),
                        error.getDefaultMessage()));
        return fieldErrors;
    }

    /**
     * lastPathNode - This function keeps the parameter name from a
     * constraint path such as search.minPrice.
     *
     * Parameters:
     * propertyPath - The full constraint property path
     *
     * Return - The last dotted segment
     */
    private static String lastPathNode(String propertyPath) {
        int dot = propertyPath.lastIndexOf('.');
        if (dot < 0) {
            return propertyPath;
        }

        return propertyPath.substring(dot + 1);
    }

    /**
     * validationProblem - This function builds the shared 400 body
     * used by every validation handler.
     *
     * Parameters:
     * fieldErrors - The field-name to message map
     *
     * Return - A bad-request problem detail
     */
    private static ProblemDetail validationProblem(
            Map<String, String> fieldErrors) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST,
                "Validation failed", "One or more fields are invalid");
        problem.setProperty("errors", fieldErrors);
        return problem;
    }

    /**
     * problem - This function builds a ProblemDetail with a status,
     * title, and detail string used by every handler above.
     *
     * Parameters:
     * status - The HTTP status to return
     * title - The short problem title
     * detail - The longer explanation
     *
     * Return - The filled problem detail
     */
    private static ProblemDetail problem(HttpStatus status, String title,
            String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status,
                detail);
        problem.setTitle(title);
        return problem;
    }
}
