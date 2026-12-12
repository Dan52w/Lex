package com.example.lexcloud.repositorios;

import com.example.lexcloud.entidades.HistorialCliente;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface HistorialCliente_Repository extends JpaRepository<HistorialCliente, Integer> {

    /** Entradas del historial de un cliente, recientes primero. */
    List<HistorialCliente> findByIdClienteOrderByCreadoEnDescIdDesc(Integer idCliente);
}
