package com.gotremi.core.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class ResourceNotFoundException extends RuntimeException {

    private final String codError;
    private final HttpStatus httpStatus;

    public ResourceNotFoundException(String message) {
        super(message);
        this.codError = "RES-404";
        this.httpStatus = HttpStatus.NOT_FOUND;
    }

    public ResourceNotFoundException(String codError, String message) {
        super(message);
        this.codError = codError;
        this.httpStatus = HttpStatus.NOT_FOUND;
    }
}
