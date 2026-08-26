package com.custom.takeout.exception;

import com.custom.takeout.common.result.Result;
import org.springframework.http.HttpStatus;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final int VALIDATION_ERROR_CODE = 40001;

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> handleMethodArgumentNotValid(MethodArgumentNotValidException exception){
        FieldError fieldError = exception.getBindingResult().getFieldError();

        String message = fieldError == null ? "Request validation failed"
        : fieldError.getField() + ": " + fieldError.getDefaultMessage();

        return Result.failure(VALIDATION_ERROR_CODE, message);
    }
}
