package com.example.lexcloud.repositorios;

import com.example.lexcloud.entidades.Persona;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface Persona_Repository extends JpaRepository<Persona, Integer> {
    Optional<Persona> findByCc(String cc);
    // Consulta para validar ID y que el campo activo sea true
    Optional<Persona> findByIdAndActivoTrue(Integer id);

    boolean existsByCc(String cc);

    // V5: personas de una firma por el vínculo directo (personas.id_firma).
    List<Persona> findByIdFirma(Integer idFirma, Pageable pageable);

    // V5: personas de una firma por firma EFECTIVA: vínculo directo
    // (personas.id_firma) o vía su registro de abogado activo. Cubre a las
    // personas creadas antes de la V5, cuyo id_firma aún es NULL pero que
    // ya pertenecían a una firma como abogadas. H7: ORDER BY p.id.
    @Query("SELECT p FROM Persona p WHERE p.idFirma = :firmaId " +
            "OR EXISTS (SELECT 1 FROM Abogado a WHERE a.persona.id = p.id " +
            "AND a.firma.id = :firmaId AND a.activo = true) " +
            "ORDER BY p.id")
    List<Persona> findByFirmaEfectiva(@Param("firmaId") Integer firmaId, Pageable pageable);

    // V5: administradores de una firma (GET /api/firmas/{id}/administradores):
    // personas con rol ADMINISTRADOR cuya firma es personas.id_firma = id
    // O la de su registro de abogado. DISTINCT: una persona admin-abogada
    // aparece por ambas vías y no debe duplicarse. Se precargan rol y login
    // (el DTO expone nombreRol y correo). H7: ORDER BY p.id.
    @Query("SELECT DISTINCT p FROM Persona p " +
            "LEFT JOIN FETCH p.rol LEFT JOIN FETCH p.login LEFT JOIN p.abogado a " +
            "WHERE p.rol.nombre = 'ADMINISTRADOR' " +
            "AND (p.idFirma = :firmaId OR a.firma.id = :firmaId) " +
            "ORDER BY p.id")
    List<Persona> findAdministradoresPorFirma(@Param("firmaId") Integer firmaId, Pageable pageable);

    // Equipo completo de una firma (GET /api/equipo, V15): personal
    // ACTIVO con rol ADMINISTRADOR, ABOGADO o SECRETARIA (comparación
    // normalizada, como la autoridad ROLE_ del JWT), por firma
    // efectiva (personas.id_firma o abogado activo de esa firma, mismo
    // criterio que findByFirmaEfectiva). Se precargan rol, login y
    // abogado con su firma (el DTO expone rol, correo, idAbogado,
    // tarjeta e idFirma sin N+1). La persona del sistema queda fuera
    // por su cc y porque su rol SISTEMA no está en la lista. H7:
    // ORDER BY p.id.
    @Query("SELECT DISTINCT p FROM Persona p " +
            "JOIN FETCH p.rol LEFT JOIN FETCH p.login " +
            "LEFT JOIN FETCH p.abogado a LEFT JOIN FETCH a.firma " +
            "WHERE p.activo = true AND p.cc <> '0000000000' " +
            "AND UPPER(TRIM(p.rol.nombre)) IN ('ADMINISTRADOR', 'ABOGADO', 'SECRETARIA') " +
            "AND (p.idFirma = :firmaId " +
            "OR (a.firma.id = :firmaId AND a.activo = true)) " +
            "ORDER BY p.id")
    List<Persona> findEquipoPorFirma(@Param("firmaId") Integer firmaId, Pageable pageable);

    // Equipo de TODAS las firmas (GET /api/equipo sin idFirma, solo
    // súper admin / admin bootstrap): misma consulta sin el filtro de
    // firma; cada fila lleva su idFirma efectivo en el DTO.
    @Query("SELECT DISTINCT p FROM Persona p " +
            "JOIN FETCH p.rol LEFT JOIN FETCH p.login " +
            "LEFT JOIN FETCH p.abogado a LEFT JOIN FETCH a.firma " +
            "WHERE p.activo = true AND p.cc <> '0000000000' " +
            "AND UPPER(TRIM(p.rol.nombre)) IN ('ADMINISTRADOR', 'ABOGADO', 'SECRETARIA') " +
            "ORDER BY p.id")
    List<Persona> findEquipoTodasLasFirmas(Pageable pageable);
}
