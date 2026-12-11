package com.example.lexcloud.entidades;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * Fila de {@code alertas_vencimiento} (tabla creada por la migración
 * V12, control de alertas de vencimientos, 11-dic-2026).
 *
 * <p>Es el registro de deduplicación: cada alerta (agenda +
 * destinatario + ventana + fecha de la agenda) existe una sola vez por
 * la restricción UNIQUE de la tabla, aunque la revisión corra cada
 * hora, al abrir la campana o tras un reinicio. La notificación visible
 * vive en {@code notificaciones} (tipo {@code VENCIMIENTO_AGENDA});
 * {@code idNotificacion} enlaza a ella para trazabilidad.</p>
 *
 * <p>FK como {@code Integer} planos, igual que {@link Notificacion}:
 * sin asociaciones perezosas que arrastrar.</p>
 */
@Entity
@Table(name = "alertas_vencimiento")
public class AlertaVencimiento {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;

    /** Agenda que vence. */
    @NotNull
    @Column(name = "id_agenda", nullable = false)
    private Integer idAgenda;

    /** Destinatario de la alerta (persona). */
    @NotNull
    @Column(name = "id_persona", nullable = false)
    private Integer idPersona;

    /** Ventana de aviso: TRES_DIAS, UN_DIA o MISMO_DIA (ver VentanaAlerta). */
    @NotNull
    @Size(max = 20)
    @Column(name = "ventana", nullable = false, length = 20)
    private String ventana;

    /** Fecha/hora de la agenda al alertar (snapshot; parte de la clave única). */
    @NotNull
    @Column(name = "fecha_agenda", nullable = false)
    private LocalDateTime fechaAgenda;

    /** Notificación creada en la bandeja. Nullable hasta crearla. */
    @Column(name = "id_notificacion")
    private Integer idNotificacion;

    /** Momento de creación de la alerta. */
    @Column(name = "creada_en", nullable = false)
    private LocalDateTime creadaEn;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getIdAgenda() {
        return idAgenda;
    }

    public void setIdAgenda(Integer idAgenda) {
        this.idAgenda = idAgenda;
    }

    public Integer getIdPersona() {
        return idPersona;
    }

    public void setIdPersona(Integer idPersona) {
        this.idPersona = idPersona;
    }

    public String getVentana() {
        return ventana;
    }

    public void setVentana(String ventana) {
        this.ventana = ventana;
    }

    public LocalDateTime getFechaAgenda() {
        return fechaAgenda;
    }

    public void setFechaAgenda(LocalDateTime fechaAgenda) {
        this.fechaAgenda = fechaAgenda;
    }

    public Integer getIdNotificacion() {
        return idNotificacion;
    }

    public void setIdNotificacion(Integer idNotificacion) {
        this.idNotificacion = idNotificacion;
    }

    public LocalDateTime getCreadaEn() {
        return creadaEn;
    }

    public void setCreadaEn(LocalDateTime creadaEn) {
        this.creadaEn = creadaEn;
    }

    // Igualdad por identidad de BD, mismo patrón que Notificacion.
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AlertaVencimiento other)) return false;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return AlertaVencimiento.class.hashCode();
    }
}
