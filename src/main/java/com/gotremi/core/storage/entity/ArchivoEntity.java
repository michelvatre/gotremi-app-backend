package com.gotremi.core.storage.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.domain.Persistable;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "archivos", schema = "util")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ArchivoEntity implements Persistable<UUID> {

    public static final String ESTATUS_ACTIVE = "ACTIVE";
    public static final String ESTATUS_PENDING = "PENDING";

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Transient
    @Builder.Default
    private boolean isNew = true;

    @Override
    public boolean isNew() {
        return this.isNew || this.createdAt == null;
    }

    @PostLoad
    @PostPersist
    public void markNotNew() {
        this.isNew = false;
    }

    @Column(name = "tenant_id", nullable = false, length = 100)
    private String tenantId;

    @Column(name = "modulo", nullable = false, length = 50)
    private String modulo;

    @Column(name = "nombre_original", nullable = false, length = 255)
    private String nombreOriginal;

    @Column(name = "storage_key", nullable = false, length = 500)
    private String storageKey;

    @Column(name = "bucket_name", nullable = false, length = 100)
    private String bucketName;

    @Column(name = "mime_type", nullable = false, length = 100)
    private String mimeType;

    @Column(name = "extension", nullable = false, length = 20)
    private String extension;

    @Column(name = "tamanio_bytes", nullable = false)
    private Long tamanioBytes;

    @Column(name = "checksum_sha256", length = 64)
    private String checksumSha256;

    @Column(name = "es_publico", nullable = false)
    private Boolean esPublico;

    @Column(name = "url_publica", length = 1000)
    private String urlPublica;

    @Column(name = "eliminado", nullable = false)
    private Boolean eliminado;

    @Column(name = "estatus", nullable = false, length = 20)
    @Builder.Default
    private String estatus = ESTATUS_ACTIVE;

    @Column(name = "upload_expires_at")
    private OffsetDateTime uploadExpiresAt;

    @Column(name = "creado_por", nullable = false, length = 100, updatable = false)
    private String creadoPor;

    @Column(name = "actualizado_por", length = 100)
    private String actualizadoPor;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        OffsetDateTime now = OffsetDateTime.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
        if (this.eliminado == null) {
            this.eliminado = false;
        }
        if (this.esPublico == null) {
            this.esPublico = false;
        }
        if (this.modulo == null || this.modulo.isBlank()) {
            this.modulo = "GENERAL";
        }
        if (this.estatus == null || this.estatus.isBlank()) {
            this.estatus = ESTATUS_ACTIVE;
        }
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = OffsetDateTime.now();
    }
}
