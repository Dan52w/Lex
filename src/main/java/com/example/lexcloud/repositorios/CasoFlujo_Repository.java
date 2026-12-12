package com.example.lexcloud.repositorios;

import com.example.lexcloud.entidades.CasoFlujo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface CasoFlujo_Repository extends JpaRepository<CasoFlujo, Integer> {

    Optional<CasoFlujo> findByCaso_Id(Integer idCaso);

    boolean existsByCaso_Id(Integer idCaso);

    /** Para enriquecer listados de casos sin N+1 (insignia de etapa). */
    List<CasoFlujo> findByCaso_IdIn(Collection<Integer> idsCaso);

    /** Editor de flujos (fase 3): casos parados hoy en una etapa. */
    long countByEtapaActual_Id(Integer idEtapa);
}
