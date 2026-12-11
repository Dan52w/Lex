package com.example.lexcloud.repositorios;

import com.example.lexcloud.entidades.Baremo_Tramo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface BaremoTramo_Repository extends JpaRepository<Baremo_Tramo, Integer> {

    /** Tramos de un baremo ordenados por cuantía inicial (el orden que usa el cálculo). */
    List<Baremo_Tramo> findByBaremoIdOrderByDesdeAsc(Integer idBaremo);

    /** ¿Ya existe un tramo que empiece en este valor dentro del baremo? */
    boolean existsByBaremoIdAndDesde(Integer idBaremo, BigDecimal desde);
}
