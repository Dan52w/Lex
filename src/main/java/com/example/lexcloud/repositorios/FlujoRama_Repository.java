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
}
