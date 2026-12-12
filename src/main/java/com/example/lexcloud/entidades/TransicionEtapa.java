package com.example.lexcloud.entidades;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Fila de {@code transiciones_etapa} (migración V16, flujos por rama).
 * Igualdad por identidad de BD, mismo patrón que el resto de entidades.
 */
@Entity
@Table(name = "transiciones_etapa")
public class TransicionEtapa {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_etapa_origen", nullable = false)
    private EtapaFlujo etapaOrigen;
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_etapa_destino", nullable = false)
    private EtapaFlujo etapaDestino;
    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 30)
    private TipoTransicion tipo;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public EtapaFlujo getEtapaOrigen() { return etapaOrigen; }
    public void setEtapaOrigen(EtapaFlujo etapaOrigen) { this.etapaOrigen = etapaOrigen; }
    public EtapaFlujo getEtapaDestino() { return etapaDestino; }
    public void setEtapaDestino(EtapaFlujo etapaDestino) { this.etapaDestino = etapaDestino; }
    public TipoTransicion getTipo() { return tipo; }
    public void setTipo(TipoTransicion tipo) { this.tipo = tipo; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TransicionEtapa other)) return false;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return TransicionEtapa.class.hashCode();
    }
}
