package com.example.lexcloud.entidades;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * Fila de {@code tokens_descarga_documento} (tabla creada por la migración
 * V8, Fase 2A-2).
 *
 * <p>Enlace firmado de descarga mediado por el backend: un usuario
 * autenticado con acceso a un documento pide un enlace
 * ({@code POST /api/documentos/{id}/enlace}) y recibe una URL con un
 * token que se canjea UNA vez y solo durante 10 minutos
 * ({@code GET /api/documentos/descargar?token=...}), sin necesidad de
 * Bearer. El token en claro NUNCA se guarda: solo su hash SHA-256
 * ({@code tokenHash}).</p>
 *
 * <p>La fila solo tiene sentido hasta {@code expiraEn}: pasado ese
 * momento el canje es 404, y {@code EnlaceDescargaService} purga las
 * filas vencidas de forma oportunista (en cada generación y canje), sin
 * scheduler, igual que {@code TokenRevocadoService} con los logouts.</p>
 *
 * <p>Los FK se mapean como {@code Integer} planos (no {@code @ManyToOne}),
 * igual que {@code TokenRevocado}: la tabla usa {@code ON DELETE CASCADE}
 * para el documento y {@code ON DELETE SET NULL} para la persona.</p>
 */
@Entity
@Table(name = "tokens_descarga_documento")
public class TokenDescargaDocumento {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;

    /** SHA-256 en hexadecimal del token. Único: un token solo se canjea una vez. */
    @NotNull
    @Size(max = 64)
    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    /** Documento que el enlace permite descargar. */
    @NotNull
    @Column(name = "id_documento", nullable = false)
    private Integer idDocumento;

    /** Quién generó el enlace (persona autenticada). Nullable. */
    @Column(name = "id_persona")
    private Integer idPersona;

    /** Expiración del enlace (creación + 10 minutos). */
    @NotNull
    @Column(name = "expira_en", nullable = false)
    private LocalDateTime expiraEn;

    /** Momento del canje. NULL = sin usar; con valor = ya consumido. */
    @Column(name = "usado_en")
    private LocalDateTime usadoEn;

    /** Momento de creación del enlace. */
    @NotNull
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public void setTokenHash(String tokenHash) {
        this.tokenHash = tokenHash;
    }

    public Integer getIdDocumento() {
        return idDocumento;
    }

    public void setIdDocumento(Integer idDocumento) {
        this.idDocumento = idDocumento;
    }

    public Integer getIdPersona() {
        return idPersona;
    }

    public void setIdPersona(Integer idPersona) {
        this.idPersona = idPersona;
    }

    public LocalDateTime getExpiraEn() {
        return expiraEn;
    }

    public void setExpiraEn(LocalDateTime expiraEn) {
        this.expiraEn = expiraEn;
    }

    public LocalDateTime getUsadoEn() {
        return usadoEn;
    }

    public void setUsadoEn(LocalDateTime usadoEn) {
        this.usadoEn = usadoEn;
    }

    public LocalDateTime getCreadoEn() {
        return creadoEn;
    }

    public void setCreadoEn(LocalDateTime creadoEn) {
        this.creadoEn = creadoEn;
    }

    // Igualdad por identidad de BD, mismo patrón que Persona/Rol.
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TokenDescargaDocumento other)) return false;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return TokenDescargaDocumento.class.hashCode();
    }
}
