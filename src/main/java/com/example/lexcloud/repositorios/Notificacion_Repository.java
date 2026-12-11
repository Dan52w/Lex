package com.example.lexcloud.repositorios;

import com.example.lexcloud.entidades.Notificacion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface Notificacion_Repository extends JpaRepository<Notificacion, Integer> {

    /**
     * Bandeja de una persona. El orden lo fija el {@link Pageable} que
     * pasa el servicio (creada_en DESC, lo más reciente primero); el
     * método no impone orden propio.
     */
    Page<Notificacion> findByIdPersona(Integer idPersona, Pageable pageable);

    /** Número de notificaciones sin leer de una persona (insignia del front). */
    long countByIdPersonaAndLeidaFalse(Integer idPersona);

    /**
     * Una notificación concreta SOLO si pertenece a la persona indicada.
     * Es la guarda de propiedad de "marcar como leída": una notificación
     * ajena responde 404, indistinguible de "no existe".
     */
    Optional<Notificacion> findByIdAndIdPersona(Integer id, Integer idPersona);

    /**
     * Marca todas las notificaciones de una persona como leídas, en una
     * sola sentencia. Devuelve el número de filas actualizadas.
     */
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Notificacion n SET n.leida = true "
            + "WHERE n.idPersona = :idPersona AND n.leida = false")
    int marcarTodasComoLeidas(@Param("idPersona") Integer idPersona);
}
