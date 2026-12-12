package com.example.lexcloud.repositorios;

import com.example.lexcloud.entidades.EtapaFlujo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EtapaFlujo_Repository extends JpaRepository<EtapaFlujo, Integer> {

    List<EtapaFlujo> findByFlujo_IdOrderByOrdenAsc(Integer idFlujo);

    /** Primera etapa del flujo (menor orden): donde nace el caso. */
    Optional<EtapaFlujo> findFirstByFlujo_IdOrderByOrdenAsc(Integer idFlujo);

    long countByFlujo_Id(Integer idFlujo);
}
