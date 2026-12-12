package com.example.lexcloud.repositorios;

import com.example.lexcloud.entidades.FlujoRama;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface FlujoRama_Repository extends JpaRepository<FlujoRama, Integer> {

    Optional<FlujoRama> findByClave(String clave);

    /** Editor de flujos (fase 3): todos, para el súper admin. */
    List<FlujoRama> findAllByOrderByIdAsc();

    /**
     * Candidatos a flujo aplicable: activos, del tipo pedido, globales
     * (id_firma NULL) o de la firma indicada, con subtipo exacto o
     * general de rama (id_subtipo_caso NULL), y vigencia que cubre la
     * fecha (NULL = sin límite). El orden de preferencia (firma sobre
     * global, subtipo exacto sobre general) lo aplica el servicio, que
     * es donde se puede testear sin BD.
     */
    @Query("SELECT f FROM FlujoRama f " +
            "WHERE f.activo = true AND f.tipoCaso.id = :idTipoCaso " +
            "AND (f.subtipoCaso IS NULL OR f.subtipoCaso.id = :idSubtipo) " +
            "AND (f.firma IS NULL OR f.firma.id = :idFirma) " +
            "AND (f.vigenciaDesde IS NULL OR f.vigenciaDesde <= :fecha) " +
            "AND (f.vigenciaHasta IS NULL OR f.vigenciaHasta >= :fecha) " +
            "ORDER BY f.id")
    List<FlujoRama> findCandidatos(@Param("idTipoCaso") Integer idTipoCaso,
                                   @Param("idSubtipo") Integer idSubtipo,
                                   @Param("idFirma") Integer idFirma,
                                   @Param("fecha") LocalDate fecha);

    /**
     * Editor de flujos (fase 3): globales + copias de la firma indicada
     * (incluye inactivas: el admin ve su copia desactivada para
     * reactivarla). Con idFirma null devuelve solo globales; el súper
     * admin usa {@link #findAllByOrderByIdAsc()} vía JpaRepository.
     */
    @Query("SELECT f FROM FlujoRama f " +
            "WHERE f.firma IS NULL OR f.firma.id = :idFirma " +
            "ORDER BY f.id")
    List<FlujoRama> findGlobalesYDeFirma(@Param("idFirma") Integer idFirma);

    /**
     * Editor de flujos (fase 3): ¿ya hay una copia ACTIVA de esta firma
     * para el mismo tipo/subtipo/vigencia? Duplicar otra dejaría dos
     * copias compitiendo en la resolución (ganaría la de menor id y la
     * nueva nunca aplicaría), así que el servicio lo rechaza con 409.
     * La vigencia se compara exacta, incluidos los NULL.
     */
    @Query("SELECT COUNT(f) > 0 FROM FlujoRama f " +
            "WHERE f.activo = true AND f.firma.id = :idFirma " +
            "AND f.tipoCaso.id = :idTipoCaso " +
            "AND ((:idSubtipo IS NULL AND f.subtipoCaso IS NULL) " +
            "     OR f.subtipoCaso.id = :idSubtipo) " +
            "AND ((:vigenciaDesde IS NULL AND f.vigenciaDesde IS NULL) " +
            "     OR f.vigenciaDesde = :vigenciaDesde) " +
            "AND ((:vigenciaHasta IS NULL AND f.vigenciaHasta IS NULL) " +
            "     OR f.vigenciaHasta = :vigenciaHasta)")
    boolean existeCopiaActiva(@Param("idFirma") Integer idFirma,
                              @Param("idTipoCaso") Integer idTipoCaso,
                              @Param("idSubtipo") Integer idSubtipo,
                              @Param("vigenciaDesde") LocalDate vigenciaDesde,
                              @Param("vigenciaHasta") LocalDate vigenciaHasta);
}
