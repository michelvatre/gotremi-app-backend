package com.gotremi.core.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class BusinessException extends RuntimeException {

    private final String codError;
    private final HttpStatus httpStatus;

    public BusinessException(String codError, String message) {
        super(message);
        this.codError = codError;
        this.httpStatus = HttpStatus.BAD_REQUEST;
    }

    public BusinessException(String codError, String message, HttpStatus httpStatus) {
        super(message);
        this.codError = codError;
        this.httpStatus = httpStatus;
    }
}
