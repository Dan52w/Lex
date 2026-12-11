package com.example.lexcloud.service;

import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface FileStorageService {
    /**
     * Tamaño máximo de subida: 10 MB (C9). Se aplica EN CÓDIGO, nunca en
     * properties. Es la ÚNICA definición del tope: la implementación, el
     * controlador, DocumentoServiceImpl y el bean MultipartConfig la
     * reutilizan (N10: antes vivía como static en la implementación, lo
     * que acoplaba a las capas superiores a la clase concreta).
     */
    long TAMANIO_MAXIMO_BYTES = 10_485_760L;

    String guardarArchivo(MultipartFile archivo, String nombreCarpeta);

    /**
     * Guarda bytes generados por el propio sistema (V13: el .docx de
     * una plantilla). Mismas validaciones que una subida (tamaño,
     * extensión permitida, Content-Type coherente y firma de
     * contenido) y mismo nombre almacenado con UUID: el archivo
     * generado pasa por la misma puerta que el subido a mano.
     *
     * @param contenido   bytes del archivo (no vacío, máx. 10 MB)
     * @param nombreArchivo nombre con extensión, p. ej. «Poder especial.docx»
     * @param contentType Content-Type coherente con la extensión
     * @param nombreCarpeta carpeta destino (firma_NIT, como en la subida)
     * @return ruta relativa almacenada
     */
    String guardarBytes(byte[] contenido, String nombreArchivo, String contentType, String nombreCarpeta);

    Resource cargarArchivo(String nombreArchivo);
    void eliminarArchivo(String rutaRelativa);

    /**
     * Valida un archivo antes de subirlo (vacío, tamaño, extensión,
     * Content-Type y firma de contenido). Método de instancia de la
     * interfaz (N10): el controlador lo llama por el bean inyectado, no
     * por la clase concreta.
     *
     * @throws IllegalArgumentException si el archivo no pasa alguna validación
     */
    void validarArchivo(MultipartFile archivo);
}
