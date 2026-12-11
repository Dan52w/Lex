package com.example.lexcloud.repositorios;

import com.example.lexcloud.entidades.Baremo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface Baremo_Repository extends JpaRepository<Baremo, Integer> {

    /** Baremo del tipo de caso, si existe (un tipo tiene, como mucho, un baremo). */
    Optional<Baremo> findByTipoCasoId(Integer idTipoCaso);

    /** ¿Ya existe un baremo para este tipo de caso? (candado de unicidad en servicio). */
    boolean existsByTipoCasoId(Integer idTipoCaso);
}
