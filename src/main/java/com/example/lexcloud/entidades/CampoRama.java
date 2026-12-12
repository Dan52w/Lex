package com.example.lexcloud.entidades;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Arrays;
import java.util.List;

/**
 * Fila de {@code campos_rama} (migración V18, flujos fase 2): campo extra
 * propio de una rama (SPOA en penal, cuantía en civil...), sembrado por
 * migración. {@code opciones} solo aplica a SELECCION y se guarda
 * separado por '|' (la API lo entrega como arreglo).
 * {@code requeridoSugerido} solo pinta aviso: nunca bloquea.
 * Igualdad por identidad de BD, mismo patrón que el resto de entidades.
 */
@Entity
@Table(name = "campos_rama")
public class CampoRama {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_tipo_caso", nullable = false)
    private Tipo_Caso tipoCaso;
    @NotNull
    @Size(max = 80)
    @Column(name = "clave", nullable = false, length = 80)
    private String clave;
    @NotNull
    @Size(max = 200)
    @Column(name = "etiqueta", nullable = false, length = 200)
    private String etiqueta;
    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 20)
    private TipoCampoRama tipo;
    @Column(name = "opciones", nullable = true, length = Integer.MAX_VALUE)
    private String opciones;
    @NotNull
    @Column(name = "requerido_sugerido", nullable = false)
    private Boolean requeridoSugerido;
    @NotNull
    @Column(name = "orden", nullable = false)
    private Integer orden;

    /** Opciones de un campo SELECCION como lista (vacía en otros tipos). */
    public List<String> opcionesComoLista() {
        if (opciones == null || opciones.isBlank()) {
            return List.of();
        }
        return Arrays.stream(opciones.split("\\|"))
                .map(String::trim)
                .filter(o -> !o.isEmpty())
                .toList();
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Tipo_Caso getTipoCaso() { return tipoCaso; }
    public void setTipoCaso(Tipo_Caso tipoCaso) { this.tipoCaso = tipoCaso; }
    public String getClave() { return clave; }
    public void setClave(String clave) { this.clave = clave; }
    public String getEtiqueta() { return etiqueta; }
    public void setEtiqueta(String etiqueta) { this.etiqueta = etiqueta; }
    public TipoCampoRama getTipo() { return tipo; }
    public void setTipo(TipoCampoRama tipo) { this.tipo = tipo; }
    public String getOpciones() { return opciones; }
    public void setOpciones(String opciones) { this.opciones = opciones; }
    public Boolean getRequeridoSugerido() { return requeridoSugerido; }
    public void setRequeridoSugerido(Boolean requeridoSugerido) { this.requeridoSugerido = requeridoSugerido; }
    public Integer getOrden() { return orden; }
    public void setOrden(Integer orden) { this.orden = orden; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CampoRama other)) return false;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return CampoRama.class.hashCode();
    }
}
