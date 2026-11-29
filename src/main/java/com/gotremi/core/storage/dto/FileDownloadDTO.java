package com.gotremi.core.storage.dto;

public record FileDownloadDTO(
        byte[] content,
        String mimeType,
        String filename,
        long sizeBytes
) {
}
