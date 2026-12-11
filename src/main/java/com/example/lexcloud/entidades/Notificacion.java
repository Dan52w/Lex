package com.example.lexcloud.entidades;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDateTime;

/**
 * Fila de {@code notificaciones} (tabla creada por la migración V8,
 * Fase 2A-2).
 *
 * <p>Bandeja de notificaciones EN APP (sin WhatsApp ni correo en este
 * lote, por decisión de alcance del 8-dic-2026). Cada fila es un aviso
 * para UNA persona ({@code idPersona}); el evento que la origina queda
 * en {@code tipo} + {@code titulo} + {@code mensaje}, y {@code idCaso}
 * enlaza al caso cuando el evento es de un caso (nullable).</p>
 *
 * <p>Los FK a persona y caso se mapean como {@code Integer} planos (no
 * {@code @ManyToOne}), igual que {@code AuditoriaSeguridad} y
 * {@code TokenRevocado}: la tabla usa {@code ON DELETE CASCADE} para la
 * persona y {@code ON DELETE SET NULL} para el caso, y así no se arrastra
 * ninguna asociación perezosa a la consulta de la bandeja.</p>
 */
@Entity
@Table(name = "notificaciones")
public class Notificacion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Integer id;

    /** Destinatario: la persona que ve la notificación en su bandeja. */
    @NotNull
    @Column(name = "id_persona", nullable = false)
    private Integer idPersona;

    /** Tipo de evento (ver NotificacionService: DOCUMENTO_SUBIDO, etc.). */
    @NotNull
    @Size(max = 50)
    @Column(name = "tipo", nullable = false, length = 50)
    private String tipo;

    /** Título corto que muestra la bandeja (máx. 200). */
    @NotNull
    @Size(max = 200)
    @Column(name = "titulo", nullable = false, length = 200)
    private String titulo;

    /** Cuerpo del aviso (sin límite de columna; el servicio lo capa a 2000). */
    @NotNull
    @Column(name = "mensaje", nullable = false, length = Integer.MAX_VALUE)
    private String mensaje;

    /** Caso relacionado, si el evento es de un caso. Nullable. */
    @Column(name = "id_caso")
    private Integer idCaso;

    /** Verdadero una vez que el destinatario la marca como leída. */
    @NotNull
    @ColumnDefault("false")
    @Column(name = "leida", nullable = false)
    private Boolean leida;

    /** Momento de creación (la bandeja ordena por este campo, DESC). */
    @Column(name = "creada_en", nullable = false)
    private LocalDateTime creadaEn;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getIdPersona() {
        return idPersona;
    }

    public void setIdPersona(Integer idPersona) {
        this.idPersona = idPersona;
    }

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo;
    }

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public String getMensaje() {
        return mensaje;
    }

    public void setMensaje(String mensaje) {
        this.mensaje = mensaje;
    }

    public Integer getIdCaso() {
        return idCaso;
    }

    public void setIdCaso(Integer idCaso) {
        this.idCaso = idCaso;
    }

    public Boolean getLeida() {
        return leida;
    }

    public void setLeida(Boolean leida) {
        this.leida = leida;
    }

    public LocalDateTime getCreadaEn() {
        return creadaEn;
    }

    public void setCreadaEn(LocalDateTime creadaEn) {
        this.creadaEn = creadaEn;
    }

    // Igualdad por identidad de BD, mismo patrón que Persona/Rol.
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Notificacion other)) return false;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Notificacion.class.hashCode();
    }
}
