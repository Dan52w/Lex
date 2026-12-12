package com.example.lexcloud.service.impl;

import com.example.lexcloud.dto.response.EquipoResponseDTO;
import com.example.lexcloud.entidades.Abogado;
import com.example.lexcloud.entidades.Persona;
import com.example.lexcloud.repositorios.Persona_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.EquipoService;
import com.example.lexcloud.util.Paginacion;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Equipo completo de una firma (GET /api/equipo, V15). Ver el
 * alcance en {@link EquipoService}.
 *
 * <p>Decisión de alcance global: el súper admin (y el admin
 * bootstrap sin firma) SIN {@code idFirma} recibe el personal de
 * todas las firmas con {@code idFirma} en cada fila, en vez de
 * exigirle el parámetro: es el mismo patrón «admin sin firma →
 * global» de los listados de clientes y abogados
 * ({@code listarMiFirma}/{@code listarTodosActivos}), y la página de
 * equipo del súper admin puede agrupar por firma o pedir una
 * concreta con {@code ?idFirma=}.</p>
 */
@Service
@Transactional(readOnly = true)
public class EquipoServiceImpl implements EquipoService {

    private final Persona_Repository personaRepository;
    private final ContextoSeguridad contextoSeguridad;

    public EquipoServiceImpl(Persona_Repository personaRepository,
                             ContextoSeguridad contextoSeguridad) {
        this.personaRepository = personaRepository;
        this.contextoSeguridad = contextoSeguridad;
    }

    @Override
    public List<EquipoResponseDTO> listarEquipo(Integer idFirmaSolicitada, int page, int size) {
        // G1: el CLIENTE no es personal de firma (403 antes de nada).
        contextoSeguridad.exigirPersonalDeFirma();

        if (idFirmaSolicitada != null) {
            // Otra firma siendo personal de una firma: 403, mismo
            // criterio que el resto de listados por firma. El súper
            // admin y el admin bootstrap pasan (alcance global).
            contextoSeguridad.verificarMismaFirma(idFirmaSolicitada);
            return aResponseList(personaRepository.findEquipoPorFirma(
                    idFirmaSolicitada, Paginacion.crear(page, size)));
        }

        Optional<Integer> firmaPropia = contextoSeguridad.idFirmaAutenticada();
        if (firmaPropia.isPresent()) {
            return aResponseList(personaRepository.findEquipoPorFirma(
                    firmaPropia.get(), Paginacion.crear(page, size)));
        }
        if (esGlobal()) {
            return aResponseList(personaRepository.findEquipoTodasLasFirmas(
                    Paginacion.crear(page, size)));
        }
        // Personal sin firma resoluble: fail-closed, como el resto de
        // guardas por firma (nunca se devuelve el equipo de nadie).
        throw new SecurityException(
                "El usuario autenticado no tiene una firma asociada.");
    }

    /** Súper admin o admin bootstrap sin firma: alcance global. */
    private boolean esGlobal() {
        return contextoSeguridad.esSuperAdmin()
                || (contextoSeguridad.esAdmin()
                        && contextoSeguridad.idFirmaAutenticada().isEmpty());
    }

    private List<EquipoResponseDTO> aResponseList(List<Persona> personas) {
        return personas.stream().map(EquipoServiceImpl::aResponse).toList();
    }

    private static EquipoResponseDTO aResponse(Persona persona) {
        // Solo un registro de abogado ACTIVO cuenta como abogado del
        // equipo: dado de baja, idAbogado y tarjeta salen null (la
        // persona sigue en el equipo por su rol y su firma).
        Abogado abogado = persona.getAbogado();
        boolean abogadoActivo = abogado != null
                && Boolean.TRUE.equals(abogado.getActivo());
        // Firma efectiva, mismo orden que ContextoSeguridad: la del
        // abogado activo manda sobre personas.id_firma.
        Integer idFirma = abogadoActivo && abogado.getFirma() != null
                ? abogado.getFirma().getId()
                : persona.getIdFirma();
        return new EquipoResponseDTO(
                persona.getId(),
                persona.getNombre(),
                persona.getApellido(),
                persona.getRol() != null ? persona.getRol().getNombre() : null,
                persona.getLogin() != null ? persona.getLogin().getCorreo() : null,
                persona.getTelefono(),
                abogadoActivo ? abogado.getId() : null,
                abogadoActivo ? abogado.getTarjeta_Profesional() : null,
                idFirma);
    }
}
