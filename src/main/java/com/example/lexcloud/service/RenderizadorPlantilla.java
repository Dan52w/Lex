package com.example.lexcloud.service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reemplazo de variables {@code {{...}}} en plantillas de documento
 * (V13, 11-dic-2026). Lógica pura, sin Spring ni base de datos, igual
 * que {@link CalculadoraLiquidacion} y {@link VentanaAlerta}: se prueba
 * con tests unitarios.
 *
 * <p>Reglas:</p>
 * <ul>
 *   <li>Variable con valor: se reemplaza por el valor (recortado).</li>
 *   <li>Variable desconocida, o conocida pero sin dato (null o en
 *       blanco): queda la marca visible {@code [sin dato: clave]} para
 *       que el abogado la complete en Word. Nunca se rompe ni se deja
 *       el {@code {{...}}} crudo, que parecería un error del sistema.</li>
 *   <li>Se toleran espacios dentro de las llaves:
 *       {@code {{ cliente.nombre }}}.</li>
 *   <li>El resto del texto queda intacto, incluidos corchetes de
 *       instrucciones tipo {@code [Completar: ...]} que traen las
 *       plantillas de ejemplo.</li>
 * </ul>
 */
public final class RenderizadorPlantilla {

    private RenderizadorPlantilla() {
    }

    private static final Pattern VARIABLE =
            Pattern.compile("\\{\\{\\s*([A-Za-z][A-Za-z0-9_.]*)\\s*}}");

    /**
     * Catálogo de variables que el servicio sabe rellenar. La página de
     * plantillas muestra esta misma lista como ayuda; si se añade una
     * variable aquí hay que añadirla también en el front
     * (src/app/(dashboard)/plantillas/page.tsx) y rellenarla en
     * PlantillaServiceImpl. Además existen las variables dinámicas
     * {@code campo.<clave>} de los campos extra de la rama del caso
     * (V18), que no van en esta lista porque dependen de la rama.
     */
    public static final List<String> VARIABLES_CATALOGO = List.of(
            "cliente.nombre",
            "cliente.cedula",
            "cliente.telefono",
            "cliente.correo",
            "cliente.direccion",
            "cliente.ciudad",
            "caso.titulo",
            "caso.descripcion",
            "caso.radicadoInterno",
            "caso.radicadoJudicial",
            "caso.tipo",
            "caso.subtipo",
            "caso.estado",
            "caso.distrito",
            "caso.fechaInicio",
            "firma.nombre",
            "firma.nit",
            "abogado.nombre",
            "abogado.cedula",
            "abogado.tarjetaProfesional",
            "abogado.telefono",
            "fecha.hoy",
            "fecha.hoyCorta");

    /**
     * Rellena la plantilla con los valores dados. Contenido null se
     * trata como vacío (la entidad lo exige no nulo; esto es defensa).
     */
    public static String renderizar(String contenido, Map<String, String> variables) {
        if (contenido == null) {
            return "";
        }
        Map<String, String> valores = variables == null ? Map.of() : variables;
        Matcher matcher = VARIABLE.matcher(contenido);
        StringBuilder resultado = new StringBuilder();
        while (matcher.find()) {
            String clave = matcher.group(1);
            String valor = valores.get(clave);
            String reemplazo = (valor == null || valor.isBlank())
                    ? "[sin dato: " + clave + "]"
                    : valor.trim();
            matcher.appendReplacement(resultado, Matcher.quoteReplacement(reemplazo));
        }
        matcher.appendTail(resultado);
        return resultado.toString();
    }

    /** Variables que usa un contenido (para ayuda/diagnóstico y tests). */
    public static Set<String> variablesUsadas(String contenido) {
        Set<String> usadas = new TreeSet<>();
        if (contenido == null) {
            return usadas;
        }
        Matcher matcher = VARIABLE.matcher(contenido);
        while (matcher.find()) {
            usadas.add(matcher.group(1));
        }
        return usadas;
    }
}
