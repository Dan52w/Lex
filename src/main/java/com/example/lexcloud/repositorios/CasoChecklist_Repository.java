package com.example.lexcloud.repositorios;

import com.example.lexcloud.entidades.CasoChecklist;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface CasoChecklist_Repository extends JpaRepository<CasoChecklist, Integer> {

    Optional<CasoChecklist> findByCaso_IdAndItem_Id(Integer idCaso, Integer idItem);

    List<CasoChecklist> findByCaso_IdAndItem_IdIn(Integer idCaso, Collection<Integer> idsItem);
}
