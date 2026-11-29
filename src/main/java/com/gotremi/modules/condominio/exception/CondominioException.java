package com.gotremi.modules.condominio.exception;

import com.gotremi.core.exception.BusinessException;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class CondominioException extends BusinessException {

    private final CondominioErrorCode errorCode;

    public CondominioException(CondominioErrorCode errorCode) {
        super(errorCode.getCodError(), errorCode.getDefaultMessage(), errorCode.getHttpStatus());
        this.errorCode = errorCode;
    }

    public CondominioException(CondominioErrorCode errorCode, String customMessage) {
        super(errorCode.getCodError(), customMessage, errorCode.getHttpStatus());
        this.errorCode = errorCode;
    }

    public CondominioException(CondominioErrorCode errorCode, String customMessage, HttpStatus httpStatus) {
        super(errorCode.getCodError(), customMessage, httpStatus);
        this.errorCode = errorCode;
    }
}
