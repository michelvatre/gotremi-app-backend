package com.gotremi.core.storage.exception;

import com.gotremi.core.exception.BusinessException;
import lombok.Getter;

@Getter
public class FileStorageException extends BusinessException {

    private final FileErrorCode fileErrorCode;

    public FileStorageException(FileErrorCode fileErrorCode) {
        super(fileErrorCode.getCodError(), fileErrorCode.getDefaultMessage(), fileErrorCode.getHttpStatus());
        this.fileErrorCode = fileErrorCode;
    }

    public FileStorageException(FileErrorCode fileErrorCode, String customMessage) {
        super(fileErrorCode.getCodError(), customMessage, fileErrorCode.getHttpStatus());
        this.fileErrorCode = fileErrorCode;
    }
}
