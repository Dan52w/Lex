package com.example.lexcloud.entidades;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;

@Entity
@Table(name = "vinculo_casos")
public class Vinculo_Caso {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;

    /**
     * Estado de gobierno del vínculo (M13). Fuente de verdad en lugar del
     * antiguo flag {@code autorizado}; la columna {@code estado} la creó la
     * migración V4 con backfill desde {@code autorizado} y CHECK
     * PENDIENTE/AUTORIZADO/RECHAZADO. Un vínculo nace PENDIENTE.
     */
    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoVinculo estado = EstadoVinculo.PENDIENTE;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_persona_firma", nullable = false)
    private Persona personaFirma; // El abogado o administrativo de la firma

    // CORRECCIÓN: Ahora apunta a Cliente en lugar de Persona
    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_cliente", nullable = false)
    private Cliente cliente;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_caso", nullable = false)
    private Caso caso;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_vinculo", nullable = false)
    private Vinculo vinculo;

    /**
     * Permisos de trabajo del vínculo (V15): qué puede hacer la persona
     * vinculada con el caso además de verlo. DEFAULT TRUE en BD y en la
     * entidad: los vínculos existentes y los nuevos sin permisos
     * explícitos conservan el comportamiento anterior (todo permitido).
     * El admin de la firma o el Principal autorizado puede recortarlos
     * (PUT /api/vinculo-casos/{id}/permisos); un administrador o el
     * Principal autorizado nunca queda limitado por estos flags.
     */
    @NotNull
    @Column(name = "puede_editar", nullable = false)
    private Boolean puedeEditar = true;

    /** Ver {@link #puedeEditar}: subir/generar/eliminar documentos. */
    @NotNull
    @Column(name = "puede_documentos", nullable = false)
    private Boolean puedeDocumentos = true;

    /** Ver {@link #puedeEditar}: crear/editar/desactivar agendas. */
    @NotNull
    @Column(name = "puede_agendar", nullable = false)
    private Boolean puedeAgendar = true;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public EstadoVinculo getEstado() {
        return estado;
    }

    public void setEstado(EstadoVinculo estado) {
        this.estado = estado;
    }

    /**
     * Compatibilidad de lectura; la fuente de verdad es {@link #estado}.
     * No usar para escribir: el estado solo cambia por las transiciones de
     * gobierno del servicio (autorizar/desautorizar/rechazar).
     */
    @Transient
    public Boolean getAutorizado() {
        return estado == EstadoVinculo.AUTORIZADO;
    }

    public Persona getPersonaFirma() {
        return personaFirma;
    }

    public void setPersonaFirma(Persona personaFirma) {
        this.personaFirma = personaFirma;
    }

    public Cliente getCliente() {
        return cliente;
    }

    public void setCliente(Cliente cliente) {
        this.cliente = cliente;
    }

    public Caso getCaso() {
        return caso;
    }

    public void setCaso(Caso caso) {
        this.caso = caso;
    }

    public Vinculo getVinculo() {
        return vinculo;
    }

    public void setVinculo(Vinculo vinculo) {
        this.vinculo = vinculo;
    }

    public Boolean getPuedeEditar() {
        return puedeEditar;
    }

    public void setPuedeEditar(Boolean puedeEditar) {
        this.puedeEditar = puedeEditar;
    }

    public Boolean getPuedeDocumentos() {
        return puedeDocumentos;
    }

    public void setPuedeDocumentos(Boolean puedeDocumentos) {
        this.puedeDocumentos = puedeDocumentos;
    }

    public Boolean getPuedeAgendar() {
        return puedeAgendar;
    }

    public void setPuedeAgendar(Boolean puedeAgendar) {
        this.puedeAgendar = puedeAgendar;
    }

    // Igualdad por identidad de BD: dos instancias representan la misma
    // fila si tienen el mismo id. Con id null (aun no persistido) solo es
    // igual a si mismo. hashCode constante por clase: el id cambia de null
    // a valor al persistir y un hash basado en el id corromperia los Set.
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Vinculo_Caso other)) return false;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Vinculo_Caso.class.hashCode();
    }
}
