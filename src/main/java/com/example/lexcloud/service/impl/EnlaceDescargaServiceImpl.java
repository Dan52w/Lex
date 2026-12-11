package com.example.lexcloud.service.impl;

import com.example.lexcloud.entidades.Documento;
import com.example.lexcloud.entidades.TokenDescargaDocumento;
import com.example.lexcloud.repositorios.Documento_Repository;
import com.example.lexcloud.repositorios.Persona_Repository;
import com.example.lexcloud.repositorios.TokenDescargaDocumento_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.AuditoriaSeguridadService;
import com.example.lexcloud.service.EnlaceDescargaService;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Enlaces firmados de descarga (Fase 2A-2, migración V8).
 *
 * <p>El token es aleatorio (32 bytes de {@link SecureRandom}, en base64url
 * sin padding) y solo se guarda su hash SHA-256 en hexadecimal: ni la
 * base de datos ni los logs contienen un token canjeable. El canje es
 * 404 indistinto para token ausente, inválido, usado, expirado o de
 * persona desactivada (sin oráculo), y ATÓMICO: el enlace se marca como
 * usado con un UPDATE condicional en una sola sentencia, así que dos
 * peticiones simultáneas con el mismo token no pueden canjearlo las dos
 * (G-E, Fase 2A-FIX).</p>
 *
 * <p>Purga oportunista de enlaces vencidos en cada generación y canje
 * (mismo patrón que {@code TokenRevocadoService}: no hay scheduler en el
 * proyecto).</p>
 */
@Service
@Transactional(readOnly = true)
public class EnlaceDescargaServiceImpl implements EnlaceDescargaService {

    /** Bytes aleatorios por token (256 bits; 43 caracteres en base64url). */
    private static final int BYTES_TOKEN = 32;

    private final TokenDescargaDocumento_Repository tokenRepository;
    private final Documento_Repository documentoRepository;
    private final Persona_Repository personaRepository;
    private final ContextoSeguridad contextoSeguridad;
    private final AuditoriaSeguridadService auditoriaService;

    public EnlaceDescargaServiceImpl(TokenDescargaDocumento_Repository tokenRepository,
                                     Documento_Repository documentoRepository,
                                     Persona_Repository personaRepository,
                                     ContextoSeguridad contextoSeguridad,
                                     AuditoriaSeguridadService auditoriaService) {
        this.tokenRepository = tokenRepository;
        this.documentoRepository = documentoRepository;
        this.personaRepository = personaRepository;
        this.contextoSeguridad = contextoSeguridad;
        this.auditoriaService = auditoriaService;
    }

    @Override
    @Transactional
    public EnlaceGenerado generarEnlace(Integer idDocumento) {
        // Sin acceso al caso del documento: 404 neutro, igual que la
        // descarga con Bearer (buscarPorId ya verifica el acceso).
        Documento documento = documentoRepository.findById(idDocumento)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        contextoSeguridad.verificarAccesoACaso(documento.getCaso().getId());

        // Purga oportunista de enlaces ya vencidos (sin scheduler).
        tokenRepository.deleteByExpiraEnBefore(LocalDateTime.now());

        byte[] aleatorio = new byte[BYTES_TOKEN];
        new SecureRandom().nextBytes(aleatorio);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(aleatorio);

        LocalDateTime ahora = LocalDateTime.now();
        TokenDescargaDocumento enlace = new TokenDescargaDocumento();
        enlace.setTokenHash(hash(token));
        enlace.setIdDocumento(documento.getId());
        enlace.setIdPersona(contextoSeguridad.idPersonaAutenticada());
        enlace.setExpiraEn(ahora.plusMinutes(MINUTOS_VALIDEZ));
        enlace.setUsadoEn(null);
        enlace.setCreadoEn(ahora);
        tokenRepository.save(enlace);

        // Fail-closed, misma transacción que la creación del enlace: si la
        // auditoría falla, no se emite el enlace. El detalle nunca lleva
        // el token (ni siquiera su hash).
        Integer idFirma = documento.getCaso() != null && documento.getCaso().getFirma() != null
                ? documento.getCaso().getFirma().getId() : null;
        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_ENLACE_DESCARGA_CREADO,
                "DOCUMENTO", documento.getId(), idFirma,
                "Enlace de descarga creado para el documento: " + documento.getNombre());

        return new EnlaceGenerado(token, enlace.getExpiraEn());
    }

    @Override
    @Transactional
    public DescargaAutorizada consumirToken(String token) {
        // Purga oportunista de enlaces ya vencidos (sin scheduler).
        tokenRepository.deleteByExpiraEnBefore(LocalDateTime.now());
        if (token == null || token.isBlank()) {
            throw new EntityNotFoundException("Recurso no encontrado");
        }
        String tokenHash = hash(token.trim());
        // Canje ATÓMICO (G-E, Fase 2A-FIX): el UPDATE condicional marca
        // el enlace como usado solo si sigue sin usar y vigente. Si
        // marca 0 filas, el token es inválido, ya usado o expirado:
        // mismo 404 indistinto. Hacerlo en una sola sentencia cierra la
        // ventana de doble canje del comprobar-luego-marcar anterior
        // (dos peticiones simultáneas ya no pueden pasar las dos la
        // comprobación).
        int marcados = tokenRepository.marcarUsadoSiVigente(tokenHash, LocalDateTime.now());
        if (marcados == 0) {
            throw new EntityNotFoundException("Recurso no encontrado");
        }
        TokenDescargaDocumento enlace = tokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        // La persona que generó el enlace debe seguir existiendo y activa:
        // si se desactivó (o se borró) después de generar el enlace, el
        // enlace muere con ella. Fail-closed. (El enlace ya quedó
        // consumido por este intento: estaba muerto de todos modos, porque
        // su emisora ya no puede descargar; el 404 sigue siendo indistinto.)
        if (enlace.getIdPersona() == null
                || personaRepository.findById(enlace.getIdPersona())
                        .map(p -> !Boolean.TRUE.equals(p.getActivo()))
                        .orElse(true)) {
            throw new EntityNotFoundException("Recurso no encontrado");
        }

        Documento documento = documentoRepository.findById(enlace.getIdDocumento())
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        return new DescargaAutorizada(documento.getId(), documento.getDireccion(),
                documento.getNombre(), documento.getCaso().getId(), enlace.getIdPersona());
    }

    /**
     * SHA-256 en hexadecimal del token. El hash es lo único que se guarda
     * y lo único que se busca: el token en claro no existe en la BD.
     */
    private static String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 existe en toda JVM: si no estuviera, nada de esto
            // podría funcionar; no se enmascara como 404.
            throw new IllegalStateException("SHA-256 no disponible en la JVM", e);
        }
    }
}
