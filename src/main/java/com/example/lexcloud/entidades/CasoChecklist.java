package com.example.lexcloud.entidades;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;

/**
 * Fila de {@code caso_checklist} (migración V16, flujos por rama).
 * Igualdad por identidad de BD, mismo patrón que el resto de entidades.
 */
@Entity
@Table(name = "caso_checklist")
public class CasoChecklist {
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
    @JoinColumn(name = "id_item", nullable = false)
    private ChecklistEtapa item;
    @NotNull
    @Column(name = "hecho", nullable = false)
    private Boolean hecho;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hecho_por", nullable = true)
    private Persona hechoPor;
    @Column(name = "hecho_en", nullable = true)
    private OffsetDateTime hechoEn;
    @Size(max = 500)
    @Column(name = "nota", nullable = true, length = 500)
    private String nota;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Caso getCaso() { return caso; }
    public void setCaso(Caso caso) { this.caso = caso; }
    public ChecklistEtapa getItem() { return item; }
    public void setItem(ChecklistEtapa item) { this.item = item; }
    public Boolean getHecho() { return hecho; }
    public void setHecho(Boolean hecho) { this.hecho = hecho; }
    public Persona getHechoPor() { return hechoPor; }
    public void setHechoPor(Persona hechoPor) { this.hechoPor = hechoPor; }
    public OffsetDateTime getHechoEn() { return hechoEn; }
    public void setHechoEn(OffsetDateTime hechoEn) { this.hechoEn = hechoEn; }
    public String getNota() { return nota; }
    public void setNota(String nota) { this.nota = nota; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CasoChecklist other)) return false;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return CasoChecklist.class.hashCode();
    }
}
