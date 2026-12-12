package com.example.lexcloud.entidades;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Fila de {@code flujos_rama} (migración V16, flujos por rama).
 * Igualdad por identidad de BD, mismo patrón que el resto de entidades.
 */
@Entity
@Table(name = "flujos_rama")
public class FlujoRama {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;
    @NotNull
    @Size(max = 80)
    @Column(name = "clave", nullable = false, length = 80)
    private String clave;
    @NotNull
    @Size(max = 200)
    @Column(name = "nombre", nullable = false, length = 200)
    private String nombre;
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_tipo_caso", nullable = false)
    private Tipo_Caso tipoCaso;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_subtipo_caso", nullable = true)
    private Subtipo_Caso subtipoCaso;
    @Size(max = 200)
    @Column(name = "version_normativa", nullable = true, length = 200)
    private String versionNormativa;
    @Column(name = "vigencia_desde", nullable = true)
    private LocalDate vigenciaDesde;
    @Column(name = "vigencia_hasta", nullable = true)
    private LocalDate vigenciaHasta;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_firma", nullable = true)
    private Firma firma;
    @NotNull
    @Column(name = "activo", nullable = false)
    private Boolean activo;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public String getClave() { return clave; }
    public void setClave(String clave) { this.clave = clave; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public Tipo_Caso getTipoCaso() { return tipoCaso; }
    public void setTipoCaso(Tipo_Caso tipoCaso) { this.tipoCaso = tipoCaso; }
    public Subtipo_Caso getSubtipoCaso() { return subtipoCaso; }
    public void setSubtipoCaso(Subtipo_Caso subtipoCaso) { this.subtipoCaso = subtipoCaso; }
    public String getVersionNormativa() { return versionNormativa; }
    public void setVersionNormativa(String versionNormativa) { this.versionNormativa = versionNormativa; }
    public LocalDate getVigenciaDesde() { return vigenciaDesde; }
    public void setVigenciaDesde(LocalDate vigenciaDesde) { this.vigenciaDesde = vigenciaDesde; }
    public LocalDate getVigenciaHasta() { return vigenciaHasta; }
    public void setVigenciaHasta(LocalDate vigenciaHasta) { this.vigenciaHasta = vigenciaHasta; }
    public Firma getFirma() { return firma; }
    public void setFirma(Firma firma) { this.firma = firma; }
    public Boolean getActivo() { return activo; }
    public void setActivo(Boolean activo) { this.activo = activo; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FlujoRama other)) return false;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return FlujoRama.class.hashCode();
    }
}
