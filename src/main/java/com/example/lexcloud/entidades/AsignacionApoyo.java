package com.example.lexcloud.entidades;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

/**
 * Asignación de apoyo (V15): una persona de apoyo (SECRETARIA o ABOGADO
 * aprendiz) apoya a un abogado de su misma firma. La crea un
 * administrador; el abogado destino decide a qué casos darle acceso
 * (aplicar-casos crea vínculos AUTORIZADO tipo 'Apoyo').
 *
 * <p>Desactivar la asignación NO quita los vínculos ya creados: se
 * retiran a mano desde el caso, para no cortar acceso sin aviso. Un par
 * apoyo+abogado solo puede tener UNA asignación activa (índice único
 * parcial en V15); el historial de desactivadas se conserva.</p>
 */
@Entity
@Table(name = "asignaciones_apoyo")
public class AsignacionApoyo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;

    /** Persona de apoyo: SECRETARIA o ABOGADO de la firma. */
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_persona_apoyo", nullable = false)
    private Persona personaApoyo;

    /** Abogado apoyado (FK a abogados: debe tener registro de abogado). */
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_abogado", nullable = false)
    private Abogado abogado;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_firma", nullable = false)
    private Firma firma;

    @NotNull
    @Column(name = "activo", nullable = false)
    private Boolean activo = true;

    @NotNull
    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    @Column(name = "desactivado_en")
    private LocalDateTime desactivadoEn;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Persona getPersonaApoyo() {
        return personaApoyo;
    }

    public void setPersonaApoyo(Persona personaApoyo) {
        this.personaApoyo = personaApoyo;
    }

    public Abogado getAbogado() {
        return abogado;
    }

    public void setAbogado(Abogado abogado) {
        this.abogado = abogado;
    }

    public Firma getFirma() {
        return firma;
    }

    public void setFirma(Firma firma) {
        this.firma = firma;
    }

    public Boolean getActivo() {
        return activo;
    }

    public void setActivo(Boolean activo) {
        this.activo = activo;
    }

    public LocalDateTime getCreadoEn() {
        return creadoEn;
    }

    public void setCreadoEn(LocalDateTime creadoEn) {
        this.creadoEn = creadoEn;
    }

    public LocalDateTime getDesactivadoEn() {
        return desactivadoEn;
    }

    public void setDesactivadoEn(LocalDateTime desactivadoEn) {
        this.desactivadoEn = desactivadoEn;
    }

    // Igualdad por identidad de BD, como el resto de entidades: dos
    // instancias representan la misma fila si tienen el mismo id; con id
    // null solo es igual a sí misma. hashCode constante por clase.
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AsignacionApoyo other)) return false;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return AsignacionApoyo.class.hashCode();
    }
}
