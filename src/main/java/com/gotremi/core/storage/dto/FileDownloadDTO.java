package com.gotremi.core.storage.dto;

import java.util.Arrays;
import java.util.Objects;

public record FileDownloadDTO(
        byte[] content,
        String mimeType,
        String filename,
        long sizeBytes
) {
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof FileDownloadDTO that)) {
            return false;
        }
        return sizeBytes == that.sizeBytes
                && Arrays.equals(content, that.content)
                && Objects.equals(mimeType, that.mimeType)
                && Objects.equals(filename, that.filename);
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(mimeType, filename, sizeBytes);
        result = 31 * result + Arrays.hashCode(content);
        return result;
    }

    @Override
    public String toString() {
        return "FileDownloadDTO["
                + "content=" + Arrays.toString(content)
                + ", mimeType=" + mimeType
                + ", filename=" + filename
                + ", sizeBytes=" + sizeBytes
                + ']';
    }
}
