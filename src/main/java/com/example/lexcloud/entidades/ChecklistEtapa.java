package com.example.lexcloud.entidades;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Fila de {@code checklist_etapa} (migración V16, flujos por rama).
 * Igualdad por identidad de BD, mismo patrón que el resto de entidades.
 */
@Entity
@Table(name = "checklist_etapa")
public class ChecklistEtapa {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_etapa", nullable = false)
    private EtapaFlujo etapa;
    @NotNull
    @Size(max = 500)
    @Column(name = "texto", nullable = false, length = 500)
    private String texto;
    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 20)
    private TipoChecklistItem tipo;
    @NotNull
    @Column(name = "sugerido", nullable = false)
    private Boolean sugerido;
    @NotNull
    @Column(name = "orden", nullable = false)
    private Integer orden;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public EtapaFlujo getEtapa() { return etapa; }
    public void setEtapa(EtapaFlujo etapa) { this.etapa = etapa; }
    public String getTexto() { return texto; }
    public void setTexto(String texto) { this.texto = texto; }
    public TipoChecklistItem getTipo() { return tipo; }
    public void setTipo(TipoChecklistItem tipo) { this.tipo = tipo; }
    public Boolean getSugerido() { return sugerido; }
    public void setSugerido(Boolean sugerido) { this.sugerido = sugerido; }
    public Integer getOrden() { return orden; }
    public void setOrden(Integer orden) { this.orden = orden; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ChecklistEtapa other)) return false;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return ChecklistEtapa.class.hashCode();
    }
}
