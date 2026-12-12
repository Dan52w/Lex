package com.example.lexcloud.dto.response;

import java.time.LocalDateTime;

/**
 * Documento temporal generado desde un cliente sin caso (V15).
 * La misma forma sirve para la respuesta de generar (201) y para
 * cada fila del listado.
 *
 * <p>{@code urlDescarga} es la ruta RELATIVA de descarga con token
 * ({@code /api/clientes/documentos/descargar?token=...}); el front la
 * une a la base de la API, igual que el enlace firmado de documentos
 * de caso. Es null cuando el registro ya venció y está pendiente de
 * limpieza. El hash del token nunca se expone.</p>
 *
 * <p>{@code generadoPor} es el nombre completo de quien lo generó
 * (null si esa persona ya no existe).</p>
 */
public record DocumentoClienteResponseDTO(
        Integer id,
        Integer idCliente,
        String nombre,
        LocalDateTime creadoEn,
        LocalDateTime expiraEn,
        String generadoPor,
        String urlDescarga
) {
}
