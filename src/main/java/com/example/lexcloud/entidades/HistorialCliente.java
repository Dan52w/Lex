package com.example.lexcloud.entidades;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * Fila de {@code historial_cliente} (tabla creada por la migración
 * V15, 11-dic-2026): historial visible de un cliente, espejo del
 * historial de caso ({@code Historial_Cambio}) pero colgando del
 * cliente y con fecha-hora. Hoy lo alimenta la generación de
 * documentos desde el cliente sin caso («Documento generado desde
 * plantilla: X — nombre»).
 *
 * <p>Los FK se mapean como {@code Integer} planos, igual que
 * {@code DocumentoCliente}: {@code ON DELETE CASCADE} para el
 * cliente y {@code ON DELETE SET NULL} para la persona autora.</p>
 */
@Entity
@Table(name = "historial_cliente")
public class HistorialCliente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;

    /** Cliente al que pertenece la entrada. */
    @NotNull
    @Column(name = "id_cliente", nullable = false)
    private Integer idCliente;

    /** Autor de la entrada (persona autenticada). Nullable (SET NULL). */
    @Column(name = "id_persona")
    private Integer idPersona;

    /** Texto visible de la entrada. */
    @NotBlank
    @Column(name = "descripcion", nullable = false, columnDefinition = "TEXT")
    private String descripcion;

    /** Momento de la entrada. */
    @NotNull
    @Column(name = "creado_en", nullable = false, updatable = false)
    private LocalDateTime creadoEn;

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

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public LocalDateTime getCreadoEn() {
        return creadoEn;
    }

    public void setCreadoEn(LocalDateTime creadoEn) {
        this.creadoEn = creadoEn;
    }

    // Igualdad por identidad de BD, mismo patrón que el resto de entidades.
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof HistorialCliente other)) return false;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return HistorialCliente.class.hashCode();
    }
}
