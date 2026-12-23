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

    FileResponseDTO confirmPresignedUpload(UUID fileId, String usuarioId, String tenantId, String clientIp);

    int purgeExpiredPendingUploads(int horasTolerancia);

    FileResponseDTO replaceFile(UUID id, MultipartFile file, String usuarioId, String tenantId, String clientIp);

    FileResponseDTO getFileMetadata(UUID id, String tenantId);

    PresignedUrlResponseDTO generatePresignedDownloadUrl(UUID id, String tenantId, String usuarioId, String clientIp);

    void deleteFile(UUID id, boolean permanent, String tenantId, String usuarioId, String clientIp);
 
    void deleteFileByUrl(String fileUrl, boolean permanent, String tenantId, String usuarioId, String clientIp);

    byte[] downloadPublicFile(UUID id);

    FileDownloadDTO downloadFileByReference(String fileReference, String tenantId, String usuarioId, String clientIp);
}
