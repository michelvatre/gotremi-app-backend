package com.gotremi.core.notification.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "notificaciones", schema = "util")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificacionEntity implements Persistable<UUID> {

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

    @Column(name = "usuario_destino_id", length = 100)
    private String usuarioDestinoId;

    @Column(name = "rol_destino", length = 50)
    private String rolDestino;

    @Column(name = "email_destino", length = 255)
    private String emailDestino;

    @Column(name = "tipo", nullable = false, length = 50)
    private String tipo;

    @Column(name = "canal", nullable = false, length = 50)
    private String canal;

    @Column(name = "titulo", nullable = false, length = 255)
    private String titulo;

    @Column(name = "contenido", nullable = false, columnDefinition = "TEXT")
    private String contenido;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadatos_json", nullable = false, columnDefinition = "JSONB")
    @Builder.Default
    private Map<String, Object> metadatosJson = new HashMap<>();

    @Column(name = "es_broadcast", nullable = false)
    @Builder.Default
    private Boolean esBroadcast = false;

    @Column(name = "enviado_por", nullable = false, length = 100, updatable = false)
    private String enviadoPor;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
        if (this.createdAt == null) {
            this.createdAt = OffsetDateTime.now();
        }
        if (this.tipo == null || this.tipo.isBlank()) {
            this.tipo = "INFO";
        }
        if (this.canal == null || this.canal.isBlank()) {
            this.canal = "WEBSOCKET";
        }
        if (this.esBroadcast == null) {
            this.esBroadcast = false;
        }
        if (this.metadatosJson == null) {
            this.metadatosJson = new HashMap<>();
        }
    }
}
