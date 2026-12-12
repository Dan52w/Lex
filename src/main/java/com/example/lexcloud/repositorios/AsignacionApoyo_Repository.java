package com.example.lexcloud.repositorios;

import com.example.lexcloud.entidades.AsignacionApoyo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AsignacionApoyo_Repository extends JpaRepository<AsignacionApoyo, Integer> {

    // Duplicada activa del mismo par apoyo+abogado (la BD tiene el índice
    // único parcial uq_asignaciones_apoyo_activa; el servicio comprueba
    // antes para devolver 409 con mensaje claro).
    boolean existsByPersonaApoyo_IdAndAbogado_IdAndActivoTrue(Integer idPersonaApoyo, Integer idAbogado);

    // Listados con FETCH de todo lo que el DTO expone (apoyo + su rol,
    // abogado + su persona, firma) para no caer en N+1 ni en lazy fuera
    // de transacción. Orden determinista por id (H7).
    String Q_BASE =
            "SELECT a FROM AsignacionApoyo a " +
            "JOIN FETCH a.personaApoyo p LEFT JOIN FETCH p.rol " +
            "JOIN FETCH a.abogado ab JOIN FETCH ab.persona " +
            "JOIN FETCH a.firma ";

    @Query(Q_BASE + "WHERE a.firma.id = :firmaId ORDER BY a.id")
    List<AsignacionApoyo> findByFirmaId(@Param("firmaId") Integer firmaId);

    // Las de una persona: como apoyo O como abogado destino (una misma
    // persona puede ser ambas cosas en asignaciones distintas; la unión
    // sale de una sola consulta, sin duplicados).
    @Query(Q_BASE + "WHERE a.personaApoyo.id = :personaId OR ab.persona.id = :personaId " +
            "ORDER BY a.id")
    List<AsignacionApoyo> findMias(@Param("personaId") Integer personaId);

    // Todas (solo súper admin, o admin bootstrap sin firma resoluble).
    @Query(Q_BASE + "ORDER BY a.id")
    List<AsignacionApoyo> findTodas();
}
