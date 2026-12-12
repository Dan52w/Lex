package com.example.lexcloud.entidades;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDateTime;

/**
 * Plantilla de documento con variables {@code {{...}}} (V13, alcance
 * personal y tipografía en V14; 11-dic-2026). Alcances: global
 * ({@code idFirma} e {@code idPersona} NULL, visible para todas las
 * firmas, gestionada solo por el súper admin), de firma
 * ({@code idFirma} dado, {@code idPersona} NULL) y personal
 * ({@code idPersona} dado, {@code idFirma} NULL: solo su dueño la ve,
 * la edita y genera con ella). FK planos (Integer), mismo patrón que
 * {@code Persona.idFirma} y {@code Notificacion}: el código trabaja con
 * ids y la integridad la impone la base de datos.
 */
@Entity
@Table(name = "plantillas_documento")
public class PlantillaDocumento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;

    @NotBlank
    @Size(max = 150)
    @Column(name = "nombre", nullable = false, length = 150)
    private String nombre;

    @Size(max = 500)
    @Column(name = "descripcion", length = 500)
    private String descripcion;

    @NotNull
    @Column(name = "contenido", nullable = false, columnDefinition = "TEXT")
    private String contenido;

    /** Firma dueña; NULL en globales y personales. */
    @Column(name = "id_firma")
    private Integer idFirma;

    /** Persona dueña (alcance personal); NULL en globales y de firma. */
    @Column(name = "id_persona")
    private Integer idPersona;

    /**
     * Flujos fase 3 (V19): rama (tipo de caso) para la que se sugiere la
     * plantilla; NULL = sirve para todas. Al generar desde un caso, las
     * de su rama van primero con recomendada=true. FK plano, como
     * idFirma/idPersona.
     */
    @Column(name = "id_tipo_caso")
    private Integer idTipoCaso;

    /** Tipografía del .docx generado (lista blanca en el servicio). */
    @NotBlank
    @Size(max = 60)
    @ColumnDefault("'Calibri'")
    @Column(name = "fuente", nullable = false, length = 60)
    private String fuente = "Calibri";

    /** Tamaño del cuerpo en puntos (9-16; el título va a +2). */
    @NotNull
    @ColumnDefault("11")
    @Column(name = "tamano_fuente", nullable = false)
    private Integer tamanoFuente = 11;

    @NotNull
    @ColumnDefault("true")
    @Column(name = "activo", nullable = false)
    private Boolean activo = true;

    @Column(name = "creada_en", nullable = false, updatable = false)
    private LocalDateTime creadaEn;

    @Column(name = "actualizada_en", nullable = false)
    private LocalDateTime actualizadaEn;

    @PrePersist
    void alCrear() {
        LocalDateTime ahora = LocalDateTime.now();
        if (creadaEn == null) {
            creadaEn = ahora;
        }
        actualizadaEn = ahora;
    }

    @PreUpdate
    void alActualizar() {
        actualizadaEn = LocalDateTime.now();
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public String getContenido() {
        return contenido;
    }

    public void setContenido(String contenido) {
        this.contenido = contenido;
    }

    public Integer getIdFirma() {
        return idFirma;
    }

    public void setIdFirma(Integer idFirma) {
        this.idFirma = idFirma;
    }

    public Integer getIdPersona() {
        return idPersona;
    }

    public void setIdPersona(Integer idPersona) {
        this.idPersona = idPersona;
    }

    public Integer getIdTipoCaso() {
        return idTipoCaso;
    }

    public void setIdTipoCaso(Integer idTipoCaso) {
        this.idTipoCaso = idTipoCaso;
    }

    public String getFuente() {
        return fuente;
    }

    public void setFuente(String fuente) {
        this.fuente = fuente;
    }

    public Integer getTamanoFuente() {
        return tamanoFuente;
    }

    public void setTamanoFuente(Integer tamanoFuente) {
        this.tamanoFuente = tamanoFuente;
    }

    public Boolean getActivo() {
        return activo;
    }

    public void setActivo(Boolean activo) {
        this.activo = activo;
    }

    public LocalDateTime getCreadaEn() {
        return creadaEn;
    }

    public void setCreadaEn(LocalDateTime creadaEn) {
        this.creadaEn = creadaEn;
    }

    public LocalDateTime getActualizadaEn() {
        return actualizadaEn;
    }

    public void setActualizadaEn(LocalDateTime actualizadaEn) {
        this.actualizadaEn = actualizadaEn;
    }

    // Igualdad por identidad de BD, mismo patrón que el resto de entidades.
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PlantillaDocumento other)) return false;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return PlantillaDocumento.class.hashCode();
    }
}
