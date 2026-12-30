package com.gotremi.core.storage.service;

import com.gotremi.core.storage.dto.FileDownloadDTO;
import com.gotremi.core.storage.dto.FileResponseDTO;
import com.gotremi.core.storage.dto.FileUploadRequestDTO;
import com.gotremi.core.storage.dto.PresignedUploadRequestDTO;
import com.gotremi.core.storage.dto.PresignedUploadResponseDTO;
import com.gotremi.core.storage.dto.PresignedUrlResponseDTO;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

public interface FileStorageService {

    FileResponseDTO uploadFile(MultipartFile file, FileUploadRequestDTO requestDTO, String usuarioId, String tenantId, String clientIp);

    PresignedUploadResponseDTO initPresignedUpload(PresignedUploadRequestDTO requestDTO, String usuarioId, String tenantId, String clientIp);

    default FileResponseDTO confirmPresignedUpload(UUID fileId, String usuarioId, String tenantId, String clientIp) {
        return confirmPresignedUpload(fileId, usuarioId, tenantId, clientIp, false);
    }

    FileResponseDTO confirmPresignedUpload(UUID fileId, String usuarioId, String tenantId, String clientIp, boolean esAdmin);

    int purgeExpiredPendingUploads(int horasTolerancia);

    default FileResponseDTO replaceFile(UUID id, MultipartFile file, String usuarioId, String tenantId, String clientIp) {
        return replaceFile(id, file, usuarioId, tenantId, clientIp, false);
    }

    FileResponseDTO replaceFile(UUID id, MultipartFile file, String usuarioId, String tenantId, String clientIp, boolean esAdmin);

    default FileResponseDTO getFileMetadata(UUID id, String tenantId) {
        return getFileMetadata(id, tenantId, null, false);
    }

    FileResponseDTO getFileMetadata(UUID id, String tenantId, String usuarioId, boolean esAdmin);

    default PresignedUrlResponseDTO generatePresignedDownloadUrl(UUID id, String tenantId, String usuarioId, String clientIp) {
        return generatePresignedDownloadUrl(id, tenantId, usuarioId, clientIp, false);
    }

    PresignedUrlResponseDTO generatePresignedDownloadUrl(UUID id, String tenantId, String usuarioId, String clientIp, boolean esAdmin);

    default void deleteFile(UUID id, boolean permanent, String tenantId, String usuarioId, String clientIp) {
        deleteFile(id, permanent, tenantId, usuarioId, clientIp, false);
    }

    void deleteFile(UUID id, boolean permanent, String tenantId, String usuarioId, String clientIp, boolean esAdmin);
 
    void deleteFileByUrl(String fileUrl, boolean permanent, String tenantId, String usuarioId, String clientIp);

    byte[] downloadPublicFile(UUID id);

    FileDownloadDTO downloadPublicFileWithMetadata(UUID id);

    FileDownloadDTO downloadFileByReference(String fileReference, String tenantId, String usuarioId, String clientIp);
}
