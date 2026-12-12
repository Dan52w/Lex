package com.example.lexcloud.dto.mappers;

import com.example.lexcloud.dto.request.CasoRequestDTO;
import com.example.lexcloud.dto.response.CasoResponseDTO;
import com.example.lexcloud.entidades.Caso;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface CasoMapper {

    // 1. De Entidad a Response (Salida)
    @Mapping(source = "estado.nombre", target = "estadoNombre")
    @Mapping(source = "estado.id", target = "idEstado")
    @Mapping(source = "subtipo_Caso.nombre", target = "subtipoNombre")
    @Mapping(source = "subtipo_Caso.id", target = "idSubtipo")
    @Mapping(source = "firma.id", target = "idFirma")
    @Mapping(source = "casoPadre.id", target = "idCasoPadre")
    // V16: etapa/flujo viven en caso_flujo; los enriquece CasoServiceImpl.
    @Mapping(target = "etapaActualNombre", ignore = true)
    @Mapping(target = "flujoNombre", ignore = true)
    CasoResponseDTO toResponse(Caso caso);

    // 2. De Request a Entidad (Entrada)
    // Nota: Los IDs se suelen manejar en el Service buscando la entidad por ID antes de mapear,
    // pero puedes ignorarlos aquí para setearlos manualmente en el Service.
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "estado", ignore = true)
    @Mapping(target = "subtipo_Caso", ignore = true)
    @Mapping(target = "casoPadre", ignore = true)
    @Mapping(target = "activo", constant = "true")
    @Mapping(target = "firma", ignore = true)
    @Mapping(target = "radicadoInterno", ignore = true)
    @Mapping(target = "radicadoJudicial", source = "radicadoJudicial")
    @Mapping(target = "vinculo_Casos", ignore = true)
    @Mapping(target = "agendas", ignore = true)
    @Mapping(target = "historial_Cambios", ignore = true)
    @Mapping(target = "documentos", ignore = true)
    @Mapping(target = "subCasos", ignore = true)
    Caso toEntity(CasoRequestDTO request);

    List<CasoResponseDTO> toResponseList(List<Caso> casos);
}
