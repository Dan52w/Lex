package com.example.lexcloud.repositorios;

import com.example.lexcloud.entidades.CasoCampoExtra;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CasoCampoExtra_Repository extends JpaRepository<CasoCampoExtra, Integer> {

    List<CasoCampoExtra> findByCaso_Id(Integer idCaso);

    Optional<CasoCampoExtra> findByCaso_IdAndCampo_Id(Integer idCaso, Integer idCampo);
}
