package com.example.lexcloud.entidades;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Fila de {@code caso_campos_extra} (migración V18, flujos fase 2): valor
 * de un campo de rama en un caso, siempre texto ya validado/normalizado
 * por el servicio según el tipo del campo (NUMERO decimal canónico,
 * FECHA ISO, SELECCION una de las opciones). Sin valor = sin fila.
 * Igualdad por identidad de BD, mismo patrón que el resto de entidades.
 */
@Entity
@Table(name = "caso_campos_extra")
public class CasoCampoExtra {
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
    @JoinColumn(name = "id_campo", nullable = false)
    private CampoRama campo;
    @NotNull
    @Size(max = 2000)
    @Column(name = "valor", nullable = false, length = 2000)
    private String valor;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Caso getCaso() { return caso; }
    public void setCaso(Caso caso) { this.caso = caso; }
    public CampoRama getCampo() { return campo; }
    public void setCampo(CampoRama campo) { this.campo = campo; }
    public String getValor() { return valor; }
    public void setValor(String valor) { this.valor = valor; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CasoCampoExtra other)) return false;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return CasoCampoExtra.class.hashCode();
    }
}
