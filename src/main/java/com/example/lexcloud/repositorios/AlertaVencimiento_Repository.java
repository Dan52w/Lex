package com.example.lexcloud.repositorios;

import com.example.lexcloud.entidades.AlertaVencimiento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Repository
public interface AlertaVencimiento_Repository extends JpaRepository<AlertaVencimiento, Integer> {

    /**
     * Reclama una alerta de forma ATÓMICA: inserta la fila solo si esa
     * alerta (agenda + destinatario + ventana + fecha de la agenda) no
     * existe todavía, apoyándose en la restricción UNIQUE de V12.
     *
     * <p>Devuelve el id de la fila creada, o {@code null} si la alerta
     * ya existía (otro ciclo de revisión, otro hilo u otra instancia la
     * reclamó antes): en ese caso NO se debe crear la notificación.
     * {@code ON CONFLICT DO NOTHING} evita la excepción por duplicado en
     * cada revisión horaria, que con save()+catch llenaría el log de
     * violaciones de unicidad esperadas.</p>
     *
     * <p>Transacción independiente ({@code REQUIRES_NEW}): el reclamo
     * se confirma de inmediato, antes de crear la notificación, para
     * que ningún otro ciclo pueda reclamar la misma alerta mientras
     * tanto. Si la creación de la notificación falla después, el
     * servicio borra el reclamo para permitir el reintento.</p>
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @Query(value = "INSERT INTO alertas_vencimiento (id_agenda, id_persona, ventana, fecha_agenda) "
            + "VALUES (:idAgenda, :idPersona, :ventana, :fechaAgenda) "
            + "ON CONFLICT (id_agenda, id_persona, ventana, fecha_agenda) DO NOTHING "
            + "RETURNING id", nativeQuery = true)
    Integer reclamarAlerta(@Param("idAgenda") Integer idAgenda,
                           @Param("idPersona") Integer idPersona,
                           @Param("ventana") String ventana,
                           @Param("fechaAgenda") LocalDateTime fechaAgenda);

    /** Enlaza la alerta reclamada con la notificación creada (trazabilidad). */
    @Modifying(clearAutomatically = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @Query("UPDATE AlertaVencimiento a SET a.idNotificacion = :idNotificacion WHERE a.id = :id")
    int vincularNotificacion(@Param("id") Integer id,
                             @Param("idNotificacion") Integer idNotificacion);

    /**
     * Borra un reclamo cuya notificación no se pudo crear, para que la
     * próxima revisión lo reintente. Transacción independiente: la
     * revisión corre en solo lectura y un DELETE dentro de ella se
     * perdería (mismo hueco G-A de las notificaciones).
     */
    @Modifying(clearAutomatically = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @Query("DELETE FROM AlertaVencimiento a WHERE a.id = :id")
    int borrarReclamo(@Param("id") Integer id);
}
