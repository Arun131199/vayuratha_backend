package com.vayurathaEcom.vayuecom.exception;

import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.dao.DataIntegrityViolationException;
import java.util.Locale;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponseDto<?>> handleValidationException(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getDefaultMessage() != null ? error.getDefaultMessage() : error.getField() + " is invalid")
                .distinct()
                .collect(Collectors.joining(", "));

        return buildResponse(HttpStatus.BAD_REQUEST, message.isBlank() ? "Invalid request" : message);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponseDto<?>> handleConstraintViolationException(ConstraintViolationException ex) {
        String message = ex.getConstraintViolations().stream()
                .map(violation -> violation.getMessage())
                .distinct()
                .collect(Collectors.joining(", "));

        return buildResponse(HttpStatus.BAD_REQUEST, message.isBlank() ? "Invalid request" : message);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponseDto<?>> handleUnreadableMessage(HttpMessageNotReadableException ex) {
        return buildResponse(HttpStatus.BAD_REQUEST, FriendlyMessage.BAD_INPUT);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponseDto<?>> handleIllegalArgumentException(IllegalArgumentException ex) {
        log.warn("Invalid input: {}", ex.getMessage());
        return buildResponse(HttpStatus.BAD_REQUEST, FriendlyMessage.of(ex, FriendlyMessage.BAD_INPUT));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiResponseDto<?>> handleResponseStatusException(ResponseStatusException ex) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
        if (status == null) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        String message = FriendlyMessage.of(ex.getReason(), fallbackFor(status));
        if (!message.equals(ex.getReason())) {
            log.warn("{} response, reason hidden from user: {}", status.value(), ex.getReason(), ex);
        }
        return buildResponse(status, message);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponseDto<?>> handleMaxUploadSizeExceeded(MaxUploadSizeExceededException ex) {
        return buildResponse(HttpStatus.PAYLOAD_TOO_LARGE,
                "The file is too large. Please choose a file smaller than 50 MB");
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<ApiResponseDto<?>> handleMultipartException(MultipartException ex) {
        return buildResponse(HttpStatus.BAD_REQUEST, "We could not read the uploaded file. Please choose the file again");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponseDto<?>> handleAccessDeniedException(AccessDeniedException ex) {
        return buildResponse(HttpStatus.FORBIDDEN, "You do not have permission to do this. Please contact your admin");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponseDto<?>> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        log.warn("Method not allowed: {} (allowed: {})", ex.getMethod(), ex.getSupportedHttpMethods());
        return buildResponse(HttpStatus.METHOD_NOT_ALLOWED, "This action is not available right now. Please update the app and try again");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponseDto<?>> handleNoResourceFound(NoResourceFoundException ex) {
        log.warn("No endpoint for {}", ex.getResourcePath());
        return buildResponse(HttpStatus.NOT_FOUND, "We could not find what you were looking for");
    }

    /** Missing or wrong-typed URL parameters, form fields and files. */
    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class,
            MissingServletRequestPartException.class, HandlerMethodValidationException.class})
    public ResponseEntity<ApiResponseDto<?>> handleBadParameter(Exception ex) {
        log.warn("Bad request parameter: {}", ex.getMessage());
        return buildResponse(HttpStatus.BAD_REQUEST, FriendlyMessage.BAD_INPUT);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiResponseDto<?>> handleMediaType(HttpMediaTypeNotSupportedException ex) {
        log.warn("Unsupported content type: {}", ex.getContentType());
        return buildResponse(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "This type of file or data is not supported");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponseDto<?>> handleDataIntegrity(DataIntegrityViolationException ex) {
        log.error("Data integrity violation", ex);
        return buildResponse(HttpStatus.CONFLICT,
                "This could not be saved. A required detail is missing, it already exists, or it is used somewhere else");
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ApiResponseDto<?>> handleRuntimeException(RuntimeException ex) {
        log.error("Runtime exception", ex);
        // Services throw plain RuntimeException / IllegalStateException with a message meant for the user.
        // Every other type (NullPointer, database, network …) is a fault of ours: never show its text.
        boolean ownMessage = ex.getClass() == RuntimeException.class || ex.getClass() == IllegalStateException.class;
        if (ownMessage && FriendlyMessage.isSafe(ex.getMessage())) {
            boolean notFound = ex.getMessage().toLowerCase(Locale.ROOT).contains("not found");
            return buildResponse(notFound ? HttpStatus.NOT_FOUND : HttpStatus.BAD_REQUEST, ex.getMessage());
        }
        return buildResponse(HttpStatus.INTERNAL_SERVER_ERROR, FriendlyMessage.GENERIC);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponseDto<?>> handleException(Exception ex) {
        log.error("Unhandled exception", ex);
        return buildResponse(HttpStatus.INTERNAL_SERVER_ERROR, FriendlyMessage.GENERIC);
    }

    private static String fallbackFor(HttpStatus status) {
        return switch (status) {
            case UNAUTHORIZED -> "Please log in to continue";
            case FORBIDDEN -> "You do not have permission to do this";
            case NOT_FOUND -> "We could not find what you were looking for";
            case CONFLICT -> "This was already changed or already exists. Please refresh and try again";
            case TOO_MANY_REQUESTS -> "Too many tries. Please wait a moment and try again";
            default -> status.is4xxClientError() ? FriendlyMessage.BAD_INPUT : FriendlyMessage.GENERIC;
        };
    }

    private ResponseEntity<ApiResponseDto<?>> buildResponse(HttpStatus status, String message) {
        return ResponseEntity.status(status)
                .body(ApiResponseDto.builder()
                        .success(false)
                        .statusCode(status.value())
                        .message(message)
                        .build());
    }
}