package com.example.lexcloud.entidades;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * Fila de {@code documentos_cliente} (tabla creada por la migración
 * V15, 11-dic-2026): documento generado desde una plantilla a partir
 * de un cliente, SIN caso.
 *
 * <p>No es un documento permanente del expediente: el .docx vive en
 * storage como archivo temporal y se descarga por un enlace con
 * token (reutilizable durante 7 días; el token en claro nunca se
 * guarda, solo su hash SHA-256 en {@code tokenHash}). Vencido el
 * plazo, la limpieza (oportunista al listar/generar y diaria
 * programada) borra el archivo y deja {@code rutaStorage} y
 * {@code tokenHash} en NULL con {@code eliminadoEn} marcado: la fila
 * queda como constancia de que el documento existió, pero ya no se
 * puede descargar.</p>
 *
 * <p>Los FK se mapean como {@code Integer} planos (no
 * {@code @ManyToOne}), igual que {@code PlantillaDocumento} y
 * {@code TokenDescargaDocumento}: la tabla usa {@code ON DELETE
 * CASCADE} para el cliente y {@code ON DELETE SET NULL} para la
 * persona que lo generó y la plantilla de origen.</p>
 */
@Entity
@Table(name = "documentos_cliente")
public class DocumentoCliente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;

    /** Cliente desde el que se generó el documento. */
    @NotNull
    @Column(name = "id_cliente", nullable = false)
    private Integer idCliente;

    /** Quién lo generó (persona autenticada). Nullable (SET NULL). */
    @Column(name = "id_persona")
    private Integer idPersona;

    /** Plantilla de origen. Nullable (SET NULL si se borra). */
    @Column(name = "id_plantilla")
    private Integer idPlantilla;

    /** Nombre del documento generado (con extensión .docx). */
    @NotBlank
    @Size(max = 255)
    @Column(name = "nombre", nullable = false, length = 255)
    private String nombre;

    /** Ruta en storage del archivo temporal; NULL tras la limpieza. */
    @Column(name = "ruta_storage", columnDefinition = "TEXT")
    private String rutaStorage;

    /**
     * SHA-256 en hexadecimal del token de descarga. Único; NULL tras
     * la limpieza. Se regenera (nuevo token, nuevo hash) cada vez que
     * el personal de la firma lista los documentos del cliente, así
     * que un enlace compartido antes deja de funcionar al listar.
     */
    @Size(max = 64)
    @Column(name = "token_hash", unique = true, length = 64)
    private String tokenHash;

    /** Vencimiento del enlace y del archivo temporal (creación + 7 días). */
    @NotNull
    @Column(name = "expira_en", nullable = false)
    private LocalDateTime expiraEn;

    /** Momento de generación. */
    @NotNull
    @Column(name = "creado_en", nullable = false, updatable = false)
    private LocalDateTime creadoEn;

    /** Momento de la limpieza; NULL mientras el archivo existe. */
    @Column(name = "eliminado_en")
    private LocalDateTime eliminadoEn;

    @PrePersist
    void alCrear() {
        if (creadoEn == null) {
            creadoEn = LocalDateTime.now();
        }
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getIdCliente() {
        return idCliente;
    }

    public void setIdCliente(Integer idCliente) {
        this.idCliente = idCliente;
    }

    public Integer getIdPersona() {
        return idPersona;
    }

    public void setIdPersona(Integer idPersona) {
        this.idPersona = idPersona;
    }

    public Integer getIdPlantilla() {
        return idPlantilla;
    }

    public void setIdPlantilla(Integer idPlantilla) {
        this.idPlantilla = idPlantilla;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getRutaStorage() {
        return rutaStorage;
    }

    public void setRutaStorage(String rutaStorage) {
        this.rutaStorage = rutaStorage;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public void setTokenHash(String tokenHash) {
        this.tokenHash = tokenHash;
    }

    public LocalDateTime getExpiraEn() {
        return expiraEn;
    }

    public void setExpiraEn(LocalDateTime expiraEn) {
        this.expiraEn = expiraEn;
    }

    public LocalDateTime getCreadoEn() {
        return creadoEn;
    }

    public void setCreadoEn(LocalDateTime creadoEn) {
        this.creadoEn = creadoEn;
    }

    public LocalDateTime getEliminadoEn() {
        return eliminadoEn;
    }

    public void setEliminadoEn(LocalDateTime eliminadoEn) {
        this.eliminadoEn = eliminadoEn;
    }

    // Igualdad por identidad de BD, mismo patrón que el resto de entidades.
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DocumentoCliente other)) return false;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return DocumentoCliente.class.hashCode();
    }
}
