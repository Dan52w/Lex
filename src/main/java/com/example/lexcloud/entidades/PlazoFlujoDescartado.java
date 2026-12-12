package com.example.lexcloud.entidades;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;

import java.time.OffsetDateTime;

/**
 * Fila de {@code plazos_flujo_descartados} (migración V18, flujos fase
 * 2): tombstone de un plazo plantilla cuya agenda de flujo el abogado
 * desactivó. El motor de plazos automáticos no lo recrea; confirmar la
 * propuesta a mano elimina el tombstone (decisión explícita).
 * Igualdad por identidad de BD, mismo patrón que el resto de entidades.
 */
@Entity
@Table(name = "plazos_flujo_descartados")
public class PlazoFlujoDescartado {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_caso", nullable = false)
    private Caso caso;
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_plazo_etapa", nullable = false)
    private PlazoEtapa plazoEtapa;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "descartado_por", nullable = true)
    private Persona descartadoPor;
    @NotNull
    @Column(name = "descartado_en", nullable = false)
    private OffsetDateTime descartadoEn;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Caso getCaso() { return caso; }
    public void setCaso(Caso caso) { this.caso = caso; }
    public PlazoEtapa getPlazoEtapa() { return plazoEtapa; }
    public void setPlazoEtapa(PlazoEtapa plazoEtapa) { this.plazoEtapa = plazoEtapa; }
    public Persona getDescartadoPor() { return descartadoPor; }
    public void setDescartadoPor(Persona descartadoPor) { this.descartadoPor = descartadoPor; }
    public OffsetDateTime getDescartadoEn() { return descartadoEn; }
    public void setDescartadoEn(OffsetDateTime descartadoEn) { this.descartadoEn = descartadoEn; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PlazoFlujoDescartado other)) return false;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return PlazoFlujoDescartado.class.hashCode();
    }
}
