package com.example.lexcloud.repositorios;

import com.example.lexcloud.entidades.Documento;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface Documento_Repository extends JpaRepository<Documento, Integer> {
    @Query("SELECT d FROM Documento d " +
            "JOIN FETCH d.caso c " +
            "JOIN FETCH d.tipo_Documento td " +
            "WHERE d.caso.id = :casoId")
    List<Documento> findByCasoId(@Param("casoId") Integer casoId);

    // Variante paginada: un caso puede acumular muchos documentos.
    // H7: ORDER BY d.id para un orden determinista entre páginas.
    @Query("SELECT d FROM Documento d " +
            "JOIN FETCH d.caso c " +
            "JOIN FETCH d.tipo_Documento td " +
            "WHERE d.caso.id = :casoId " +
            "ORDER BY d.id")
    List<Documento> findByCasoId(@Param("casoId") Integer casoId, Pageable pageable);

    // Fase 2B-2: documentos de TODOS los casos de una ficha de cliente
    // (portal, "mis documentos"). El alcance lo decide la ficha, con el
    // mismo criterio que Q_CASOS_DEL_CLIENTE: vínculo AUTORIZADO y caso
    // activo. Solo variante paginada. H7: ORDER BY d.id.
    // DISTINCT: un caso puede tener varios vínculos de la misma ficha
    // (distinto personal de firma); sin DISTINCT el mismo documento se
    // repetiría una vez por vínculo.
    @Query("SELECT DISTINCT d FROM Documento d " +
            "JOIN FETCH d.caso c " +
            "JOIN FETCH d.tipo_Documento td " +
            "JOIN c.vinculo_Casos vc " +
            "WHERE vc.cliente.id = :clienteId " +
            "AND vc.estado = com.example.lexcloud.entidades.EstadoVinculo.AUTORIZADO " +
            "AND c.activo = true " +
            "ORDER BY d.id")
    List<Documento> findDocumentosDelCliente(@Param("clienteId") Integer clienteId, Pageable pageable);
}
