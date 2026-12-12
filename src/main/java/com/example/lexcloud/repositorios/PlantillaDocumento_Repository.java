package com.example.lexcloud.repositorios;

import com.example.lexcloud.entidades.PlantillaDocumento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PlantillaDocumento_Repository extends JpaRepository<PlantillaDocumento, Integer> {

    /**
     * Plantillas visibles para una persona de una firma: las globales,
     * las de su firma y sus personales (V14), en ese orden y por
     * nombre. Nunca personales de otro. Incluye inactivas: la página
     * de gestión las muestra con su estado y el selector de generación
     * filtra las activas (el servicio rechaza generar desde una
     * inactiva).
     */
    @Query("SELECT p FROM PlantillaDocumento p "
            + "WHERE (p.idFirma IS NULL AND p.idPersona IS NULL) "
            + "OR p.idFirma = :firmaId "
            + "OR p.idPersona = :personaId "
            + "ORDER BY CASE WHEN p.idPersona IS NOT NULL THEN 2 "
            + "WHEN p.idFirma IS NULL THEN 0 ELSE 1 END, p.nombre")
    List<PlantillaDocumento> findVisiblesParaFirmaYPersona(
            @Param("firmaId") Integer firmaId,
            @Param("personaId") Integer personaId);

    /** Globales + personales propias (personal sin firma resoluble). */
    @Query("SELECT p FROM PlantillaDocumento p "
            + "WHERE (p.idFirma IS NULL AND p.idPersona IS NULL) "
            + "OR p.idPersona = :personaId "
            + "ORDER BY CASE WHEN p.idPersona IS NOT NULL THEN 1 ELSE 0 END, p.nombre")
    List<PlantillaDocumento> findGlobalesYPersonales(@Param("personaId") Integer personaId);

    /** Todas, para el súper admin (globales, de firma, personales). */
    @Query("SELECT p FROM PlantillaDocumento p "
            + "ORDER BY CASE WHEN p.idPersona IS NOT NULL THEN 2 "
            + "WHEN p.idFirma IS NULL THEN 0 ELSE 1 END, p.nombre")
    List<PlantillaDocumento> findTodasOrdenadas();

    /**
     * Duplicado de nombre en el mismo alcance, sin distinción de
     * mayúsculas. El alcance destino se expresa con los dos ids:
     * personal si {@code personaId} no es null; si no, global cuando
     * {@code firmaId} es null y de esa firma cuando no. {@code
     * idExcluir} permite renombrar conservando el nombre al editar
     * (null al crear). La unicidad dura la imponen los índices
     * parciales de V14; esta comprobación da el 409 con mensaje claro
     * antes del save.
     */
    @Query("SELECT COUNT(p) FROM PlantillaDocumento p "
            + "WHERE LOWER(p.nombre) = LOWER(:nombre) "
            + "AND ((:personaId IS NOT NULL AND p.idPersona = :personaId) "
            + "OR (:personaId IS NULL AND p.idPersona IS NULL "
            + "AND ((:firmaId IS NULL AND p.idFirma IS NULL) "
            + "OR p.idFirma = :firmaId))) "
            + "AND (:idExcluir IS NULL OR p.id <> :idExcluir)")
    long contarDuplicadas(@Param("nombre") String nombre,
                          @Param("firmaId") Integer firmaId,
                          @Param("personaId") Integer personaId,
                          @Param("idExcluir") Integer idExcluir);
}
