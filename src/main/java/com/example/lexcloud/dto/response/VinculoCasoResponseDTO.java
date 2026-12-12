package com.example.lexcloud.dto.response;

public record VinculoCasoResponseDTO(Integer id,
                                     Integer idPersona,
                                     String nombrePersona,
                                     Integer idCliente,
                                     String nombreCliente,
                                     String ccCliente,
                                     Integer idCaso,
                                     String tituloCaso,
                                     Integer idVinculo,
                                     String nombreVinculo,
                                     boolean autorizado,
                                     // V15: permisos de trabajo del vínculo
                                     // (editar caso / documentos / agendas).
                                     boolean puedeEditar,
                                     boolean puedeDocumentos,
                                     boolean puedeAgendar) {
}
