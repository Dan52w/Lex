package com.example.lexcloud.repositorios;

import com.example.lexcloud.entidades.TransicionEtapa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TransicionEtapa_Repository extends JpaRepository<TransicionEtapa, Integer> {

    List<TransicionEtapa> findByEtapaOrigen_Id(Integer idEtapaOrigen);
}
