package com.example.lexcloud.service;

import com.example.lexcloud.dto.response.DocumentoClienteResponseDTO;
import com.example.lexcloud.dto.response.HistorialClienteResponseDTO;

import java.util.List;

/**
 * Documentos generados desde un cliente SIN caso (V15, 11-dic-2026)
 * y su historial visible.
 *
 * <p>El documento NO se registra como documento permanente de un
 * expediente: es un .docx temporal en storage con un enlace de
 * descarga reutilizable durante {@link #DIAS_VALIDEZ} días (token
 * aleatorio de 32 bytes, solo se guarda su hash SHA-256, mismo
 * patrón que {@link EnlaceDescargaService} pero sin consumo: el
 * enlace se puede abrir varias veces hasta vencer). Vencido el
 * plazo se borran archivo y token (limpieza oportunista al listar y
 * al generar, más una tarea diaria programada) y la fila queda como
 * constancia con {@code eliminadoEn} marcado.</p>
 *
 * <p>Acceso: personal de la firma del cliente (administrador,
 * abogado o secretaria de esa firma; el súper admin y el admin
 * bootstrap, global). Cliente de otra firma o inexistente: 404
 * neutro. Rol CLIENTE: 403 (guarda G1 de
 * {@code ContextoSeguridad.verificarAccesoACliente}). La plantilla
 * debe ser visible para quien genera (global, de la firma del
 * cliente o personal propia) y estar activa; en caso contrario, el
 * mismo 404 neutro.</p>
 */
public interface DocumentoClienteService {

    /** Días de validez del enlace y del archivo temporal desde su generación. */
    int DIAS_VALIDEZ = 7;

    /** Ruta relativa de la descarga pública con token (sin el token). */
    String RUTA_DESCARGA = "/api/clientes/documentos/descargar";

    /** Datos que el controlador necesita para servir la descarga con token. */
    record DescargaAutorizada(Integer idDocumentoCliente, String rutaStorage,
                              String nombre, Integer idCliente,
                              Integer idPersonaGenerador, Integer idFirma) {
    }

    /**
     * Genera el .docx desde la plantilla con las variables de cliente,
     * firma, abogado (quien genera) y fecha; las de caso quedan
     * «[sin dato: ...]». Registra la fila temporal, la entrada de
     * historial del cliente y la auditoría (fail-closed, misma
     * transacción; si algo revierte, el archivo subido se compensa
     * borrándolo).
     *
     * @return el documento temporal con su {@code urlDescarga} vigente
     */
    DocumentoClienteResponseDTO generar(Integer idCliente, Integer idPlantilla);

    /**
     * Documentos no eliminados del cliente, recientes primero. Antes
     * limpia los vencidos de ese cliente. Para cada registro vigente
     * REGENERA el token (el hash guardado no permite recuperar el
     * anterior): la {@code urlDescarga} devuelta es la única válida y
     * cualquier enlace compartido antes deja de funcionar. Un registro
     * vencido pendiente de limpieza sale con {@code urlDescarga} null.
     */
    List<DocumentoClienteResponseDTO> listar(Integer idCliente);

    /** Historial visible del cliente, recientes primero. */
    List<HistorialClienteResponseDTO> historial(Integer idCliente);

    /**
     * Resuelve un token de descarga (vía pública, sin Bearer): válido
     * solo si existe, no está eliminado y no ha vencido. Cualquier otra
     * situación es el mismo 404 neutro, sin oráculo. NO consume el
     * token: el enlace es reutilizable hasta vencer.
     */
    DescargaAutorizada resolverDescarga(String token);

    /**
     * Limpieza global de vencidos (tarea diaria programada): borra el
     * archivo de storage y marca la fila eliminada (ruta y token en
     * NULL). Si el borrado en storage falla, la fila queda intacta
     * para reintentarlo en la próxima limpieza y se sigue con las
     * demás; nunca lanza por un archivo concreto.
     *
     * @return cuántas filas se limpiaron en esta corrida (lote acotado)
     */
    int limpiarVencidos();
}
