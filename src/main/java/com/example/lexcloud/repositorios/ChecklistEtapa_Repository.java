package com.example.lexcloud.repositorios;

import com.example.lexcloud.entidades.ChecklistEtapa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ChecklistEtapa_Repository extends JpaRepository<ChecklistEtapa, Integer> {

    List<ChecklistEtapa> findByEtapa_IdOrderByOrdenAsc(Integer idEtapa);

    /** Editor de flujos (fase 3): checklist de todo un flujo. */
    List<ChecklistEtapa> findByEtapa_Flujo_IdOrderByOrdenAsc(Integer idFlujo);
}
