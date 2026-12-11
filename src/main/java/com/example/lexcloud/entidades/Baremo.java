package com.example.lexcloud.entidades;

import jakarta.persistence.*;
import jakarta.validation.constraints.Size;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Baremo configurable por tipo de caso (V7, Fase 2A-1).
 *
 * <p>Un baremo por tipo de caso ({@code UNIQUE(id_tipo_caso)}): el baremo
 * fija los tramos de liquidación que se aplican a los casos de ese tipo.
 * La vigencia es informativa para la gestión y operativa para el cálculo:
 * {@code BaremoServiceImpl} rechaza calcular con un baremo fuera de su
 * vigencia (o inactivo).</p>
 */
@Entity
@Table(name = "baremo")
public class Baremo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_tipo_caso", nullable = false, unique = true)
    private Tipo_Caso tipoCaso;

    @Size(max = 255)
    @Column(name = "descripcion", length = 255)
    private String descripcion;

    @Column(name = "vigencia_desde")
    private LocalDate vigenciaDesde;

    @Column(name = "vigencia_hasta")
    private LocalDate vigenciaHasta;

    @Column(name = "activo", nullable = false)
    private Boolean activo = true;

    @JsonIgnore
    @OneToMany(mappedBy = "baremo", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Baremo_Tramo> tramos = new ArrayList<>();

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Tipo_Caso getTipoCaso() {
        return tipoCaso;
    }

    public void setTipoCaso(Tipo_Caso tipoCaso) {
        this.tipoCaso = tipoCaso;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public LocalDate getVigenciaDesde() {
        return vigenciaDesde;
    }

    public void setVigenciaDesde(LocalDate vigenciaDesde) {
        this.vigenciaDesde = vigenciaDesde;
    }

    public LocalDate getVigenciaHasta() {
        return vigenciaHasta;
    }

    public void setVigenciaHasta(LocalDate vigenciaHasta) {
        this.vigenciaHasta = vigenciaHasta;
    }

    public Boolean getActivo() {
        return activo;
    }

    public void setActivo(Boolean activo) {
        this.activo = activo;
    }

    public List<Baremo_Tramo> getTramos() {
        return tramos;
    }

    public void setTramos(List<Baremo_Tramo> tramos) {
        this.tramos = tramos;
    }

    // Igualdad por identidad de BD: dos instancias representan la misma
    // fila si tienen el mismo id. Con id null (aun no persistido) solo es
    // igual a si mismo. hashCode constante por clase: el id cambia de null
    // a valor al persistir y un hash basado en el id corromperia los Set.
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Baremo other)) return false;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Baremo.class.hashCode();
    }
}
