package com.example.lexcloud.repositorios;

import com.example.lexcloud.entidades.TokenDescargaDocumento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface TokenDescargaDocumento_Repository extends JpaRepository<TokenDescargaDocumento, Integer> {

    /** Busca el enlace por el hash SHA-256 del token presentado. */
    Optional<TokenDescargaDocumento> findByTokenHash(String tokenHash);

    /**
     * Canje ATÓMICO (G-E, Fase 2A-FIX): marca el enlace como usado SOLO
     * si sigue sin usar y vigente, en una única sentencia UPDATE.
     * Devuelve cuántas filas se marcaron (0 o 1: {@code token_hash} es
     * UNIQUE). Dos canjes concurrentes del mismo token no pueden marcar
     * los dos: el segundo UPDATE se bloquea en la fila hasta que el
     * primero confirme y entonces el {@code WHERE usadoEn IS NULL} ya
     * no casa (0 filas). Sin esto, el comprobar-luego-marcar del
     * servicio dejaba una ventana de doble canje.
     */
    @Modifying
    @Query("UPDATE TokenDescargaDocumento t SET t.usadoEn = :ahora "
            + "WHERE t.tokenHash = :tokenHash AND t.usadoEn IS NULL AND t.expiraEn > :ahora")
    int marcarUsadoSiVigente(@Param("tokenHash") String tokenHash,
                             @Param("ahora") LocalDateTime ahora);

    /**
     * Purga oportunista: borra las filas cuya expiración ya pasó (el
     * enlace correspondiente ya no es canjeable ni sin usar). La llama
     * {@code EnlaceDescargaService} en cada generación y canje; no hay
     * scheduler. Mismo patrón que {@code TokenRevocado_Repository}.
     */
    void deleteByExpiraEnBefore(LocalDateTime fecha);
}
