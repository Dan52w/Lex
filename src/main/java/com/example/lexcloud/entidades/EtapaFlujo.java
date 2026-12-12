package com.example.lexcloud.entidades;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Fila de {@code etapas_flujo} (migración V16, flujos por rama).
 * Igualdad por identidad de BD, mismo patrón que el resto de entidades.
 */
@Entity
@Table(name = "etapas_flujo")
public class EtapaFlujo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_flujo", nullable = false)
    private FlujoRama flujo;
    @NotNull
    @Size(max = 80)
    @Column(name = "clave", nullable = false, length = 80)
    private String clave;
    @NotNull
    @Size(max = 200)
    @Column(name = "nombre", nullable = false, length = 200)
    private String nombre;
    @NotNull
    @Column(name = "orden", nullable = false)
    private Integer orden;
    @NotNull
    @Column(name = "es_terminal", nullable = false)
    private Boolean esTerminal;
    @NotNull
    @Column(name = "es_salida_anticipada", nullable = false)
    private Boolean esSalidaAnticipada;
    @Column(name = "descripcion", nullable = true, length = Integer.MAX_VALUE)
    private String descripcion;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public FlujoRama getFlujo() { return flujo; }
    public void setFlujo(FlujoRama flujo) { this.flujo = flujo; }
    public String getClave() { return clave; }
    public void setClave(String clave) { this.clave = clave; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public Integer getOrden() { return orden; }
    public void setOrden(Integer orden) { this.orden = orden; }
    public Boolean getEsTerminal() { return esTerminal; }
    public void setEsTerminal(Boolean esTerminal) { this.esTerminal = esTerminal; }
    public Boolean getEsSalidaAnticipada() { return esSalidaAnticipada; }
    public void setEsSalidaAnticipada(Boolean esSalidaAnticipada) { this.esSalidaAnticipada = esSalidaAnticipada; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof EtapaFlujo other)) return false;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return EtapaFlujo.class.hashCode();
    }
}
