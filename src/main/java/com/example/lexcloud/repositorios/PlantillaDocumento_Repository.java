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
     * Plantillas visibles para una firma: las globales (id_firma NULL)
     * primero y luego las propias, por nombre. Incluye inactivas: la
     * página de gestión las muestra con su estado y el selector de
     * generación filtra las activas (el servicio rechaza generar desde
     * una inactiva).
     */
    @Query("SELECT p FROM PlantillaDocumento p "
            + "WHERE p.idFirma IS NULL OR p.idFirma = :firmaId "
            + "ORDER BY CASE WHEN p.idFirma IS NULL THEN 0 ELSE 1 END, p.nombre")
    List<PlantillaDocumento> findVisiblesParaFirma(@Param("firmaId") Integer firmaId);

    /** Solo las globales (personal sin firma resoluble). */
    List<PlantillaDocumento> findByIdFirmaIsNullOrderByNombreAsc();

    /** Todas, para el súper admin (globales primero). */
    @Query("SELECT p FROM PlantillaDocumento p "
            + "ORDER BY CASE WHEN p.idFirma IS NULL THEN 0 ELSE 1 END, p.nombre")
    List<PlantillaDocumento> findTodasOrdenadas();

    /**
     * Duplicado de nombre en el mismo alcance (global o la firma dada),
     * sin distinción de mayúsculas. {@code idExcluir} permite renombrar
     * una plantilla conservando su nombre al editarla (null al crear).
     * La unicidad dura la imponen los índices parciales de V13; esta
     * comprobación da el 409 con mensaje claro antes del save.
     */
    @Query("SELECT COUNT(p) FROM PlantillaDocumento p "
            + "WHERE LOWER(p.nombre) = LOWER(:nombre) "
            + "AND ((:firmaId IS NULL AND p.idFirma IS NULL) OR p.idFirma = :firmaId) "
            + "AND (:idExcluir IS NULL OR p.id <> :idExcluir)")
    long contarDuplicadas(@Param("nombre") String nombre,
                          @Param("firmaId") Integer firmaId,
                          @Param("idExcluir") Integer idExcluir);
}
