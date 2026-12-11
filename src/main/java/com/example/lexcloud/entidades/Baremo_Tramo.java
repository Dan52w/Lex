package com.example.lexcloud.entidades;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.math.BigDecimal;

/**
 * Tramo de un baremo (V7, Fase 2A-1).
 *
 * <p>Un tramo cubre el intervalo semiabierto de cuantía
 * {@code [desde, hasta)}: una cuantía exactamente igual a {@code hasta}
 * pertenece al tramo siguiente. {@code hasta == null} marca el tramo
 * final abierto (sin límite superior). El honorario del tramo es
 * {@code min(cuantía * porcentaje / 100, topeMaximo)}; con
 * {@code topeMaximo == null} no hay tope. Ver
 * {@code CalculadoraLiquidacion} para la fórmula exacta.</p>
 */
@Entity
@Table(name = "baremo_tramo",
        uniqueConstraints = @UniqueConstraint(columnNames = {"id_baremo", "desde"}))
public class Baremo_Tramo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    @JsonIgnore
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_baremo", nullable = false)
    private Baremo baremo;

    @NotNull
    @DecimalMin(value = "0", inclusive = true)
    @Column(name = "desde", nullable = false, precision = 19, scale = 2)
    private BigDecimal desde;

    @DecimalMin(value = "0", inclusive = false)
    @Column(name = "hasta", precision = 19, scale = 2)
    private BigDecimal hasta;

    @NotNull
    @DecimalMin(value = "0", inclusive = false)
    @DecimalMax(value = "100", inclusive = true)
    @Column(name = "porcentaje", nullable = false, precision = 5, scale = 2)
    private BigDecimal porcentaje;

    @DecimalMin(value = "0", inclusive = true)
    @Column(name = "tope_maximo", precision = 19, scale = 2)
    private BigDecimal topeMaximo;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Baremo getBaremo() {
        return baremo;
    }

    public void setBaremo(Baremo baremo) {
        this.baremo = baremo;
    }

    public BigDecimal getDesde() {
        return desde;
    }

    public void setDesde(BigDecimal desde) {
        this.desde = desde;
    }

    public BigDecimal getHasta() {
        return hasta;
    }

    public void setHasta(BigDecimal hasta) {
        this.hasta = hasta;
    }

    public BigDecimal getPorcentaje() {
        return porcentaje;
    }

    public void setPorcentaje(BigDecimal porcentaje) {
        this.porcentaje = porcentaje;
    }

    public BigDecimal getTopeMaximo() {
        return topeMaximo;
    }

    public void setTopeMaximo(BigDecimal topeMaximo) {
        this.topeMaximo = topeMaximo;
    }

    // Igualdad por identidad de BD: dos instancias representan la misma
    // fila si tienen el mismo id. Con id null (aun no persistido) solo es
    // igual a si mismo. hashCode constante por clase: el id cambia de null
    // a valor al persistir y un hash basado en el id corromperia los Set.
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Baremo_Tramo other)) return false;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Baremo_Tramo.class.hashCode();
    }
}
