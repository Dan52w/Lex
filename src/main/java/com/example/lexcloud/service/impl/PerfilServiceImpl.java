package com.example.lexcloud.service.impl;

import com.example.lexcloud.dto.request.PerfilUpdateRequestDTO;
import com.example.lexcloud.dto.response.PerfilResponseDTO;
import com.example.lexcloud.entidades.Persona;
import com.example.lexcloud.repositorios.Firma_Repository;
import com.example.lexcloud.repositorios.Persona_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.AuditoriaSeguridadService;
import com.example.lexcloud.service.PerfilService;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Perfil propio: ver y editar nombre, apellido y teléfono de la persona
 * del token. Nada más es editable por esta vía (ver
 * {@link PerfilUpdateRequestDTO}): la contraseña queda fuera por
 * decisión de producto (demo pública con cuentas de prueba compartidas)
 * y correo/rol/firma/activo/cc son administrativos, con sus propios
 * flujos solo-admin.
 *
 * <p>Funciona para cualquier rol autenticado sobre su propia persona,
 * incluido CLIENTE con persona vinculada. Si la persona del token no
 * existe (cuenta sin persona), la respuesta es el 404 neutro habitual,
 * sin distinguir el motivo.</p>
 */
@Service
@Transactional(readOnly = true)
public class PerfilServiceImpl implements PerfilService {

    private final Persona_Repository personaRepository;
    private final Firma_Repository firmaRepository;
    private final ContextoSeguridad contextoSeguridad;
    private final AuditoriaSeguridadService auditoriaService;

    public PerfilServiceImpl(Persona_Repository personaRepository,
                             Firma_Repository firmaRepository,
                             ContextoSeguridad contextoSeguridad,
                             AuditoriaSeguridadService auditoriaService) {
        this.personaRepository = personaRepository;
        this.firmaRepository = firmaRepository;
        this.contextoSeguridad = contextoSeguridad;
        this.auditoriaService = auditoriaService;
    }

    @Override
    public PerfilResponseDTO obtenerPerfil() {
        return aResponse(personaAutenticada());
    }

    @Override
    @Transactional
    public PerfilResponseDTO actualizarPerfil(PerfilUpdateRequestDTO request) {
        Persona persona = personaAutenticada();
        // La persona sistema nunca se edita (mismo veto que
        // PersonaServiceImpl); en la práctica no tiene login, pero la
        // guarda es barata y fail-closed.
        if (contextoSeguridad.esPersonaSistema(persona)) {
            throw new SecurityException("No tiene permisos para editar esta persona.");
        }
        // M9 (mismo criterio que PersonaServiceImpl): una persona
        // inactiva no se edita.
        if (Boolean.FALSE.equals(persona.getActivo())) {
            throw new IllegalStateException("No se puede actualizar una persona inactiva.");
        }

        String nombre = request.nombre().trim();
        String apellido = request.apellido().trim();
        String telefono = request.telefono().trim();

        // Solo se anotan los NOMBRES de los campos que cambian, nunca
        // sus valores: el detalle de auditoría no lleva datos personales.
        List<String> cambios = new ArrayList<>();
        if (!nombre.equals(persona.getNombre())) {
            cambios.add("nombre");
        }
        if (!apellido.equals(persona.getApellido())) {
            cambios.add("apellido");
        }
        if (!telefono.equals(persona.getTelefono())) {
            cambios.add("teléfono");
        }

        persona.setNombre(nombre);
        persona.setApellido(apellido);
        persona.setTelefono(telefono);
        personaRepository.save(persona);

        // Fail-closed, misma transacción que la actualización (mismo
        // criterio que baremos): sin constancia no hay cambio. Guardar
        // sin cambios también se audita, con el detalle que lo dice.
        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_PERFIL_ACTUALIZADO,
                "PERSONA", persona.getId(),
                contextoSeguridad.idFirmaAutenticada().orElse(null),
                cambios.isEmpty()
                        ? "Actualización de perfil propio sin cambios"
                        : "Actualización de perfil propio: " + String.join(", ", cambios));

        return aResponse(persona);
    }

    /**
     * La persona del token. El id sale siempre de la sesión, nunca de la
     * petición: no hay forma de apuntar a otra persona.
     */
    private Persona personaAutenticada() {
        return personaRepository.findById(contextoSeguridad.idPersonaAutenticada())
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
    }

    private PerfilResponseDTO aResponse(Persona persona) {
        // Firma efectiva (directa o vía abogado activo), el mismo
        // criterio de GET /api/auth/me. Sin firma: null y el front
        // muestra «Sin firma».
        Integer idFirma = contextoSeguridad.idFirmaAutenticada().orElse(null);
        String nombreFirma = idFirma == null ? null
                : firmaRepository.findById(idFirma)
                        .map(firma -> firma.getNombre())
                        .orElse(null);
        return new PerfilResponseDTO(
                persona.getId(),
                persona.getNombre(),
                persona.getApellido(),
                persona.getTelefono(),
                contextoSeguridad.correoAutenticado(),
                persona.getCc(),
                persona.getRol() != null ? persona.getRol().getNombre() : null,
                idFirma,
                nombreFirma);
    }
}
