package com.example.lexcloud.repositorios;

import com.example.lexcloud.entidades.PlazoEtapa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PlazoEtapa_Repository extends JpaRepository<PlazoEtapa, Integer> {

    List<PlazoEtapa> findByEtapa_IdOrderByIdAsc(Integer idEtapa);

    /** Plazos de caducidad/prescripción de todo el flujo (al crear el caso). */
    List<PlazoEtapa> findByEtapa_Flujo_IdAndEsCaducidadTrueOrderByIdAsc(Integer idFlujo);

    /** Editor de flujos (fase 3) y fechas disparadoras: plazos de todo un flujo. */
    List<PlazoEtapa> findByEtapa_Flujo_IdOrderByIdAsc(Integer idFlujo);
}
