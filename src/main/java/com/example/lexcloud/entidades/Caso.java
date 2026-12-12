package com.example.lexcloud.entidades;

import jakarta.persistence.*;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.NotNull;
import com.fasterxml.jackson.annotation.JsonIgnore;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "casos")
public class Caso {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;

    @NotNull
    @Size(max = 255)
    @Column(name = "titulo", nullable = false)
    private String titulo;

    @NotNull
    @Column(name = "descripcion", nullable = false, length = Integer.MAX_VALUE)
    private String descripcion;

    @NotNull
    @Column(name = "fecha_inicio", nullable = false)
    private LocalDate fecha_Inicio;

    @NotNull
    @ColumnDefault("true")
    @Column(name = "activo", nullable = false)
    private Boolean activo;

    @NotNull
    @Pattern(regexp = "\\d{10}")
    @Column(name = "radicado_interno", nullable = false, unique = true, length = 10)
    private String radicadoInterno;

    @NotNull
    @Pattern(regexp = "\\d{23}")
    @Column(name = "radicado_judicial", nullable = false, unique = true, length = 23)
    private String radicadoJudicial;

    /**
     * Distrito judicial del caso (Fase 2B-1, migración V9). Texto libre
     * normalizado por el servicio (trim; blanco = NULL), máx. 100
     * caracteres. Nullable: los casos creados antes de V9 no lo tienen y
     * un caso sin distrito no se puede asignar por distrito (400) hasta
     * que se le fije uno. La compatibilidad con el distrito de cobertura
     * del abogado se compara normalizada (sin espacios extremos, sin
     * distinción de mayúsculas/minúsculas); no hay tabla catálogo (ver
     * V9: decisión documentada).
     */
    @Size(max = 100)
    @Column(name = "distrito_judicial", length = 100)
    private String distritoJudicial;

    /**
     * Flujos por rama (V16): fecha del hecho que dispara la
     * caducidad/prescripción (hecho dañoso, terminación del contrato,
     * vencimiento del título, pago en repetición...). Nullable: sin
     * ella no se agenda caducidad automática al crear el caso.
     */
    @Column(name = "fecha_hecho")
    private LocalDate fechaHecho;

    /**
     * Flujos por rama (V16): fecha en que se entiende notificado el
     * acto/demanda. Si la notificación fue electrónica, ya incluye los
     * 2 días hábiles de la Ley 2213/2022 (ver EventoPlazo.NOTIFICACION).
     */
    @Column(name = "fecha_notificacion")
    private LocalDate fechaNotificacion;

    /**
     * Flujos fase 2 (V18): fecha de la audiencia de referencia de los
     * plazos con evento AUDIENCIA (p. ej. lectura del fallo penal).
     * Nullable: sin ella esos plazos quedan como propuesta sin fecha.
     */
    @Column(name = "fecha_audiencia")
    private LocalDate fechaAudiencia;

    /**
     * Flujos fase 2 (V18): fecha de ejecutoria (firmeza) de la
     * providencia, disparadora de los plazos con evento EJECUTORIA.
     */
    @Column(name = "fecha_ejecutoria")
    private LocalDate fechaEjecutoria;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_estado", nullable = false)
    private Estado estado;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_subtipo_caso", nullable = false)
    private Subtipo_Caso subtipo_Caso;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_firma", nullable = false)
    private Firma firma;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_caso_padre")
    private Caso casoPadre;

    @JsonIgnore
    @OneToMany(mappedBy = "casoPadre", cascade = CascadeType.ALL)
    private List<Caso> subCasos = new ArrayList<>();

    @JsonIgnore
    @OneToMany(mappedBy = "caso")
    private Set<Vinculo_Caso> vinculo_Casos = new LinkedHashSet<>();

    @JsonIgnore
    @OneToMany(mappedBy = "caso")
    private Set<Agenda> agendas = new LinkedHashSet<>();

    @JsonIgnore
    @OneToMany(mappedBy = "caso")
    private Set<Historial_Cambio> historial_Cambios = new LinkedHashSet<>();

    @JsonIgnore
    @OneToMany(mappedBy = "caso")
    private Set<Documento> documentos = new LinkedHashSet<>();

    public Firma getFirma() {
        return firma;
    }

    public void setFirma(Firma firma) {
        this.firma = firma;
    }

    public Caso getCasoPadre() {
        return casoPadre;
    }

    public void setCasoPadre(Caso casoPadre) {
        this.casoPadre = casoPadre;
    }

    public List<Caso> getSubCasos() {
        return subCasos;
    }

    public void setSubCasos(List<Caso> subCasos) {
        this.subCasos = subCasos;
    }

    public Set<Vinculo_Caso> getVinculo_Casos() {
        return vinculo_Casos;
    }

    public void setVinculo_Casos(Set<Vinculo_Caso> vinculo_Casos) {
        this.vinculo_Casos = vinculo_Casos;
    }

    public Set<Agenda> getAgendas() {
        return agendas;
    }

    public void setAgendas(Set<Agenda> agendas) {
        this.agendas = agendas;
    }

    public Set<Historial_Cambio> getHistorial_Cambios() {
        return historial_Cambios;
    }

    public void setHistorial_Cambios(Set<Historial_Cambio> historial_Cambios) {
        this.historial_Cambios = historial_Cambios;
    }

    public Set<Documento> getDocumentos() {
        return documentos;
    }

    public void setDocumentos(Set<Documento> documentos) {
        this.documentos = documentos;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public Estado getEstado() {
        return estado;
    }

    public void setEstado(Estado estado) {
        this.estado = estado;
    }

    public Subtipo_Caso getSubtipo_Caso() {
        return subtipo_Caso;
    }

    public void setSubtipo_Caso(Subtipo_Caso subtipo_Caso) {
        this.subtipo_Caso = subtipo_Caso;
    }

    public LocalDate getFecha_Inicio() {
        return fecha_Inicio;
    }

    public void setFecha_Inicio(LocalDate fecha_Inicio) {
        this.fecha_Inicio = fecha_Inicio;
    }

    public Boolean getActivo() {
        return activo;
    }

    public void setActivo(Boolean activo) {
        this.activo = activo;
    }

    public String getRadicadoInterno() {
        return radicadoInterno;
    }

    public void setRadicadoInterno(String radicadoInterno) {
        this.radicadoInterno = radicadoInterno;
    }

    public String getRadicadoJudicial() {
        return radicadoJudicial;
    }

    public void setRadicadoJudicial(String radicadoJudicial) {
        this.radicadoJudicial = radicadoJudicial;
    }

    public LocalDate getFechaHecho() {
        return fechaHecho;
    }

    public void setFechaHecho(LocalDate fechaHecho) {
        this.fechaHecho = fechaHecho;
    }

    public LocalDate getFechaNotificacion() {
        return fechaNotificacion;
    }

    public void setFechaNotificacion(LocalDate fechaNotificacion) {
        this.fechaNotificacion = fechaNotificacion;
    }

    public LocalDate getFechaAudiencia() {
        return fechaAudiencia;
    }

    public void setFechaAudiencia(LocalDate fechaAudiencia) {
        this.fechaAudiencia = fechaAudiencia;
    }

    public LocalDate getFechaEjecutoria() {
        return fechaEjecutoria;
    }

    public void setFechaEjecutoria(LocalDate fechaEjecutoria) {
        this.fechaEjecutoria = fechaEjecutoria;
    }

    public String getDistritoJudicial() {
        return distritoJudicial;
    }

    public void setDistritoJudicial(String distritoJudicial) {
        this.distritoJudicial = distritoJudicial;
    }

    // Igualdad por identidad de BD: dos instancias representan la misma
    // fila si tienen el mismo id. Con id null (aun no persistido) solo es
    // igual a si mismo. hashCode constante por clase: el id cambia de null
    // a valor al persistir y un hash basado en el id corromperia los Set.
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Caso other)) return false;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Caso.class.hashCode();
    }
}
