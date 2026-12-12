package com.example.lexcloud.repositorios;

import com.example.lexcloud.entidades.DocumentoCliente;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface DocumentoCliente_Repository extends JpaRepository<DocumentoCliente, Integer> {

    /** Busca el documento temporal por el hash SHA-256 del token presentado. */
    Optional<DocumentoCliente> findByTokenHash(String tokenHash);

    /**
     * Documentos no eliminados de un cliente, recientes primero. Incluye
     * vencidos aún no limpiados (su urlDescarga sale null en el servicio).
     */
    List<DocumentoCliente> findByIdClienteAndEliminadoEnIsNullOrderByCreadoEnDescIdDesc(Integer idCliente);

    /**
     * Vencidos y aún no limpiados de un cliente (limpieza oportunista
     * al listar y al generar). {@code expiraEn <= ahora}: en el instante
     * exacto del vencimiento el enlace ya no es válido.
     */
    List<DocumentoCliente> findByIdClienteAndEliminadoEnIsNullAndExpiraEnLessThanEqual(
            Integer idCliente, LocalDateTime ahora);

    /**
     * Vencidos y aún no limpiados de todas las firmas, por lote
     * (limpieza diaria programada). El llamador acota con el Pageable.
     */
    List<DocumentoCliente> findByEliminadoEnIsNullAndExpiraEnLessThanEqualOrderByExpiraEnAscIdAsc(
            LocalDateTime ahora, Pageable pageable);
}
