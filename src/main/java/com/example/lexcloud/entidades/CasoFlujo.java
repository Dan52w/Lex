package com.example.lexcloud.entidades;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/**
 * Fila de {@code caso_flujo} (migración V16, flujos por rama).
 * Igualdad por identidad de BD, mismo patrón que el resto de entidades.
 */
@Entity
@Table(name = "caso_flujo")
public class CasoFlujo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;
    @NotNull
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_caso", nullable = false, unique = true)
    private Caso caso;
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_flujo", nullable = false)
    private FlujoRama flujo;
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_etapa_actual", nullable = false)
    private EtapaFlujo etapaActual;
    @NotNull
    @Column(name = "entro_en", nullable = false)
    private OffsetDateTime entroEn;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "asignado_por", nullable = true)
    private Persona asignadoPor;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Caso getCaso() { return caso; }
    public void setCaso(Caso caso) { this.caso = caso; }
    public FlujoRama getFlujo() { return flujo; }
    public void setFlujo(FlujoRama flujo) { this.flujo = flujo; }
    public EtapaFlujo getEtapaActual() { return etapaActual; }
    public void setEtapaActual(EtapaFlujo etapaActual) { this.etapaActual = etapaActual; }
    public OffsetDateTime getEntroEn() { return entroEn; }
    public void setEntroEn(OffsetDateTime entroEn) { this.entroEn = entroEn; }
    public Persona getAsignadoPor() { return asignadoPor; }
    public void setAsignadoPor(Persona asignadoPor) { this.asignadoPor = asignadoPor; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CasoFlujo other)) return false;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return CasoFlujo.class.hashCode();
    }
}
