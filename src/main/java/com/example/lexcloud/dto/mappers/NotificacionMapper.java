package com.example.lexcloud.dto.mappers;

import com.example.lexcloud.dto.response.NotificacionResponseDTO;
import com.example.lexcloud.entidades.Notificacion;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface NotificacionMapper {
    // Los campos se llaman igual en la entidad y en el DTO (id, tipo,
    // titulo, mensaje, idCaso, leida, creadaEn): MapStruct los mapea
    // solos, sin @Mapping.
    NotificacionResponseDTO toResponse(Notificacion notificacion);

    List<NotificacionResponseDTO> toResponseList(List<Notificacion> notificaciones);
}
