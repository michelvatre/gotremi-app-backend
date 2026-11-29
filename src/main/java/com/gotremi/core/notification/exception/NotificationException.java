package com.gotremi.core.notification.exception;

import com.gotremi.core.exception.BusinessException;
import lombok.Getter;

@Getter
public class NotificationException extends BusinessException {

    private final NotificationErrorCode errorCode;

    public NotificationException(NotificationErrorCode errorCode) {
        super(errorCode.getCodError(), errorCode.getDefaultMessage(), errorCode.getHttpStatus());
        this.errorCode = errorCode;
    }

    public NotificationException(NotificationErrorCode errorCode, String customMessage) {
        super(errorCode.getCodError(), customMessage, errorCode.getHttpStatus());
        this.errorCode = errorCode;
    }
}
