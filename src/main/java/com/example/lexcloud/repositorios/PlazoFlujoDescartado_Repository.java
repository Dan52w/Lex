package com.example.lexcloud.repositorios;

import com.example.lexcloud.entidades.PlazoFlujoDescartado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlazoFlujoDescartado_Repository
        extends JpaRepository<PlazoFlujoDescartado, Integer> {

    boolean existsByCaso_IdAndPlazoEtapa_Id(Integer idCaso, Integer idPlazoEtapa);

    Optional<PlazoFlujoDescartado> findByCaso_IdAndPlazoEtapa_Id(
            Integer idCaso, Integer idPlazoEtapa);

    List<PlazoFlujoDescartado> findByCaso_Id(Integer idCaso);
}
