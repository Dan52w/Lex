package com.example.lexcloud.service.impl;

import com.example.lexcloud.entidades.EstadoVinculo;
import com.example.lexcloud.entidades.Vinculo_Caso;
import com.example.lexcloud.repositorios.VinculoCaso_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Predicate;

/**
 * Guarda de permisos por vínculo (V15): además de tener acceso al caso
 * (vínculo AUTORIZADO, ver {@code ContextoSeguridad.verificarAccesoACaso}),
 * trabajar en él exige el permiso del vínculo — editar el caso,
 * documentos o agendas.
 *
 * <p>Exentos siempre: un administrador (el llamador ya pasó
 * {@code verificarAccesoACaso}, así que es admin de la firma del caso,
 * súper admin o admin bootstrap) y el Principal AUTORIZADO del caso. El
 * resto necesita {@code puede_editar} / {@code puede_documentos} /
 * {@code puede_agendar} en true en alguno de sus vínculos AUTORIZADO con
 * el caso (con datos viejos multi-cliente puede haber más de uno; basta
 * que uno conceda el permiso). Sin permiso: {@link SecurityException}
 * (403) con mensaje claro, porque el actor SÍ ve el caso: no hay oráculo
 * que proteger.</p>
 *
 * <p>Precondición de todos los métodos: el llamador ya verificó el
 * acceso al caso con {@code verificarAccesoACaso(idCaso)} (403 CLIENTE y
 * 404 neutro sin acceso viven allí, no aquí).</p>
 */
@Component
public class GuardaPermisosVinculo {

    private final ContextoSeguridad contextoSeguridad;
    private final VinculoCaso_Repository vinculoCasoRepository;

    public GuardaPermisosVinculo(ContextoSeguridad contextoSeguridad,
                                 VinculoCaso_Repository vinculoCasoRepository) {
        this.contextoSeguridad = contextoSeguridad;
        this.vinculoCasoRepository = vinculoCasoRepository;
    }

    /** Editar el caso (PUT /api/casos/{id}) exige {@code puede_editar}. */
    public void exigirPuedeEditar(Integer idCaso) {
        exigir(idCaso, vc -> !Boolean.FALSE.equals(vc.getPuedeEditar()),
                "No tienes permiso para editar este caso. Pide al abogado principal "
                        + "o a un administrador que ajuste tus permisos de apoyo.");
    }

    /** Subir/generar/eliminar documentos exige {@code puede_documentos}. */
    public void exigirPuedeDocumentos(Integer idCaso) {
        exigir(idCaso, vc -> !Boolean.FALSE.equals(vc.getPuedeDocumentos()),
                "No tienes permiso para trabajar documentos en este caso. Pide al "
                        + "abogado principal o a un administrador que ajuste tus permisos de apoyo.");
    }

    /** Crear/editar/desactivar agendas del caso exige {@code puede_agendar}. */
    public void exigirPuedeAgendar(Integer idCaso) {
        exigir(idCaso, vc -> !Boolean.FALSE.equals(vc.getPuedeAgendar()),
                "No tienes permiso para agendar en este caso. Pide al abogado "
                        + "principal o a un administrador que ajuste tus permisos de apoyo.");
    }

    private void exigir(Integer idCaso, Predicate<Vinculo_Caso> permiso, String mensaje) {
        // Admin exento: verificarAccesoACaso ya acotó su alcance (su
        // firma, o global si es súper admin/bootstrap).
        if (contextoSeguridad.esAdmin()) {
            return;
        }
        Integer yo = contextoSeguridad.idPersonaAutenticada();
        List<Vinculo_Caso> misVinculos = vinculoCasoRepository
                .findByPersonaFirma_IdAndCaso_IdAndEstado(yo, idCaso, EstadoVinculo.AUTORIZADO);
        boolean permitido = misVinculos.stream()
                .anyMatch(vc -> esPrincipal(vc) || permiso.test(vc));
        if (!permitido) {
            throw new SecurityException(mensaje);
        }
    }

    /** Verdadero si el vínculo es de tipo 'Principal' (por nombre, como el resto). */
    private static boolean esPrincipal(Vinculo_Caso vc) {
        return vc.getVinculo() != null && vc.getVinculo().getNombre() != null
                && VinculoCaso_Repository.VINCULO_PRINCIPAL
                        .equalsIgnoreCase(vc.getVinculo().getNombre().trim());
    }
}
