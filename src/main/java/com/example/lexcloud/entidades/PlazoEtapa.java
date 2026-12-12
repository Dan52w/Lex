package com.example.lexcloud.entidades;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Fila de {@code plazos_etapa} (migración V16, flujos por rama).
 * Igualdad por identidad de BD, mismo patrón que el resto de entidades.
 */
@Entity
@Table(name = "plazos_etapa")
public class PlazoEtapa {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_etapa", nullable = false)
    private EtapaFlujo etapa;
    @NotNull
    @Size(max = 200)
    @Column(name = "nombre", nullable = false, length = 200)
    private String nombre;
    @Column(name = "cantidad", nullable = true)
    private Integer cantidad;
    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_termino", nullable = false, length = 30)
    private TipoTermino tipoTermino;
    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "evento", nullable = false, length = 30)
    private EventoPlazo evento;
    @NotNull
    @Column(name = "es_caducidad", nullable = false)
    private Boolean esCaducidad;
    @Column(name = "descripcion", nullable = true, length = Integer.MAX_VALUE)
    private String descripcion;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public EtapaFlujo getEtapa() { return etapa; }
    public void setEtapa(EtapaFlujo etapa) { this.etapa = etapa; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public Integer getCantidad() { return cantidad; }
    public void setCantidad(Integer cantidad) { this.cantidad = cantidad; }
    public TipoTermino getTipoTermino() { return tipoTermino; }
    public void setTipoTermino(TipoTermino tipoTermino) { this.tipoTermino = tipoTermino; }
    public EventoPlazo getEvento() { return evento; }
    public void setEvento(EventoPlazo evento) { this.evento = evento; }
    public Boolean getEsCaducidad() { return esCaducidad; }
    public void setEsCaducidad(Boolean esCaducidad) { this.esCaducidad = esCaducidad; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PlazoEtapa other)) return false;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return PlazoEtapa.class.hashCode();
    }
}
