package com.example.lexcloud.security;

import com.example.lexcloud.entidades.EstadoVinculo;
import com.example.lexcloud.repositorios.TokenRevocado_Repository;
import com.example.lexcloud.security.jwt.JwtUtil;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Suite A4 reescrita (P0-A4 del plan) para el modelo rearmado
 * (Bearer + {@code jti} + revocación V6), contra la API REAL
 * (HTTP + JPA + filtros + JWT), en PostgreSQL de Testcontainers
 * (o Postgres local con {@code -Dlexcloud.test.postgres=local}),
 * con datos 100% ficticios. Ver A4BaseIT para el diseño.
 *
 * <p>Orden fijo por nombre (t01..t12). Los logins están presupuestados
 * (ver A4BaseIT): los tokens de A y de la admin se cachean por clase,
 * t09 usa un login fresco propio (lo revoca) y t11 hace 6 intentos.
 *
 * <p>Semántica del rearmado (difiere del snapshot):
 * <ul>
 *   <li>Sin acceso a un recurso de otra firma, la respuesta es 404
 *       neutro (indistinguible de "no existe"), no 403: es el contrato
 *       de {@code ContextoSeguridad.verificarAccesoACaso} y de los
 *       servicios que filtran por firma. El 403 queda para las
 *       denegaciones que NO revelan existencia (falta de rol, operar
 *       en otra firma con el recurso ya localizado, auto-gobierno).</li>
 *   <li>Sin {@code /api/miembros}: el alta es {@code POST /api/personas}
 *       + {@code POST /api/abogados} + {@code POST /api/equipo-abogados}.</li>
 *   <li>Sin cookies ni {@code /api/auth/refresh}: el logout revoca el
 *       {@code jti} (V6) y reutilizar el token da 401.</li>
 * </ul>
 *
 * <p><b>PENDIENTE-P0 (tests escritos contra la semántica objetivo,
 * hoy en rojo hasta que el porte de controles P0 en {@code src/main}
 * aterrice):</b> t05 (alta de abogado/equipo sin admin), t11
 * (bloqueo por cuenta) y t12 ({@code existe-correo} solo-admin).
 * Ver {@code fusion-fase1-a4.md}.
 */
@TestMethodOrder(MethodOrderer.MethodName.class)
class A4SecurityIT extends A4BaseIT {

    @DynamicPropertySource
    static void propiedadesA4(DynamicPropertyRegistry registry) {
        registrarPropiedades(registry, BD_SEGURIDAD);
    }

    @Autowired
    TokenRevocado_Repository tokenRevocadoRepository;

    @Autowired
    JwtUtil jwtUtil;

    @BeforeAll
    void sembrarA4() {
        sembrarFixture();
    }

    // ---------- 1. Casos de otra firma ----------

    @Test
    void t01_usuarioA_noLeeEditaNiBorraCasosDeB() {
        var f = fixture();
        String token = tokenA();
        Integer casoB = f.casoB().getId();

        // 404 neutro (verificarAccesoACaso), sin datos de B.
        ResponseEntity<String> get = get("/api/casos/" + casoB, token);
        assertEquals(HttpStatus.NOT_FOUND, get.getStatusCode());
        assertFalse(cuerpo(get).contains("Caso Ficticio B"));

        // El PUT debe llevar un cuerpo válido (@Valid corre antes que la
        // guarda): fecha_Inicio es obligatoria en CasoRequestDTO.
        String casoJson = "{\"idPersonaCreador\":" + f.personaA().getId()
                + ",\"idCliente\":" + f.clienteB().getId()
                + ",\"titulo\":\"Caso Ficticio B modificado\",\"descripcion\":\"x\""
                + ",\"fecha_Inicio\":\"2026-01-01\""
                + ",\"idEstado\":" + f.estadoSinDefinir().getId()
                + ",\"idSubtipo\":" + f.subtipoRaiz().getId()
                + ",\"idFirma\":" + f.firmaB().getId() + "}";
        ResponseEntity<String> put = putJson("/api/casos/" + casoB, token, casoJson);
        assertEquals(HttpStatus.NOT_FOUND, put.getStatusCode());

        ResponseEntity<String> del = delete("/api/casos/" + casoB, token);
        assertEquals(HttpStatus.NOT_FOUND, del.getStatusCode());
        assertTrue(casoRepository.findById(casoB).orElseThrow().getActivo(),
                "El caso B no debe haberse desactivado por el intento de A");

        // Controles positivos: /mis-casos usa el token (sin idPersona en
        // la URL) y el súper buscador con la propia persona de A.
        ResponseEntity<String> mios = get("/api/casos/mis-casos", token);
        assertEquals(HttpStatus.OK, mios.getStatusCode());
        assertTrue(cuerpo(mios).contains("Caso Ficticio A"));
        assertFalse(cuerpo(mios).contains("Caso Ficticio B"));
        ResponseEntity<String> global = get("/api/casos/buscar/global?idPersona="
                + f.personaA().getId() + "&query=Ficticio", token);
        assertEquals(HttpStatus.OK, global.getStatusCode());
        assertTrue(cuerpo(global).contains("Caso Ficticio A"));
        assertFalse(cuerpo(global).contains("Caso Ficticio B"));
    }

    // ---------- 2. Clientes de otra firma ----------

    @Test
    void t02_usuarioA_noLeeEditaNiBorraClientesDeB() {
        var f = fixture();
        String token = tokenA();
        Integer clienteB = f.clienteB().getId();

        // 404 por diseño (buscarPorId filtra por firma del token), sin datos de B.
        ResponseEntity<String> get = get("/api/clientes/" + clienteB, token);
        assertEquals(HttpStatus.NOT_FOUND, get.getStatusCode());
        assertFalse(cuerpo(get).contains("Cliente Ficticio B"));

        // PUT y DELETE sí llegan a la guarda de firma: 403.
        String clienteJson = "{\"identificacion\":\"900000002\",\"nombres\":\"Cliente Ficticio B\","
                + "\"primerApellido\":\"Ficticio\",\"fechaNacimiento\":\"1985-05-05\","
                + "\"telefonoMovil\":\"3000000001\",\"correo\":\"a4-cliente-b@ejemplo.test\","
                + "\"idFirma\":" + f.firmaB().getId() + ",\"idTipoCliente\":"
                + f.tipoCliente().getId() + "}";
        ResponseEntity<String> put = putJson("/api/clientes/" + clienteB, token,
                clienteJson);
        assertEquals(HttpStatus.FORBIDDEN, put.getStatusCode());

        ResponseEntity<String> del = delete("/api/clientes/" + clienteB, token);
        assertEquals(HttpStatus.FORBIDDEN, del.getStatusCode());
        assertTrue(clienteRepository.findById(clienteB).orElseThrow().getActivo());

        ResponseEntity<String> mios = get("/api/clientes/mi-firma", token);
        assertEquals(HttpStatus.OK, mios.getStatusCode());
        assertFalse(cuerpo(mios).contains("Cliente Ficticio B"));
    }

    // ---------- 3. Documentos de otra firma ----------

    @Test
    void t03_usuarioA_noDescargaNiBorraDocumentosDeB() {
        var f = fixture();
        String token = tokenA();
        Integer docB = f.documentoB().getId();
        reiniciarContadorStorage();

        // 404 neutro (buscarPorId/eliminar verifican acceso al caso).
        assertEquals(HttpStatus.NOT_FOUND, get("/api/documentos/" + docB, token)
                .getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND,
                get("/api/documentos/descargar/" + docB, token).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, delete("/api/documentos/" + docB, token)
                .getStatusCode());
        // El intento no borró el registro ni tocó el almacenamiento
        // (el 404 llega antes del FileStorageService: cero peticiones
        // al stub de Storage).
        assertTrue(documentoRepository.findById(docB).isPresent());
        assertEquals(0, peticionesStoragePost());
        assertEquals(0, peticionesStorageGet());
        assertEquals(0, peticionesStorageDelete());
    }

    // ---------- 4. Agenda e historial de casos de otra firma ----------

    @Test
    void t04_usuarioA_noVeAgendaNiHistorialDeCasosDeB() {
        var f = fixture();
        String token = tokenA();
        // buscarPorId y los listados por caso verifican acceso al caso:
        // 404 neutro en los tres (el listado por caso propaga el 404;
        // solo el caso raíz devuelve lista vacía).
        assertEquals(HttpStatus.NOT_FOUND,
                get("/api/agendas/" + f.agendaB().getId(), token).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND,
                get("/api/agendas/caso/" + f.casoB().getId(), token).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND,
                get("/api/historial-cambios/caso/" + f.casoB().getId(), token)
                        .getStatusCode());
    }

    // ---------- 5. Sin rol admin no crea roles/firmas/catálogos,
    // ni cambia roles ni da de alta miembros ----------

    @Test
    void t05_sinAdmin_noCreaRolesFirmasCatalogosNiMiembros() {
        var f = fixture();
        String token = tokenA();
        // Roles y firmas: solo súper admin (403).
        assertEquals(HttpStatus.FORBIDDEN,
                postJson("/api/roles", token, "{\"nombre\":\"Rol Ficticio A4\"}")
                        .getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN,
                putJson("/api/roles/" + f.rolAbogado().getId(), token,
                        "{\"nombre\":\"Rol Ficticio A4\"}").getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN,
                postJson("/api/firmas", token,
                        "{\"nombre\":\"Firma Intrusa\",\"nit\":\"900000099-9\",\"integrante\":1}")
                        .getStatusCode());
        // Catálogos: solo súper admin (403).
        assertEquals(HttpStatus.FORBIDDEN,
                postJson("/api/tipo-casos", token, "{\"nombre\":\"Tipo Ficticio A4\"}")
                        .getStatusCode());
        // Alta de persona: solo admin (403).
        String personaJson = "{\"nombre\":\"Intruso\",\"apellido\":\"Ficticio\","
                + "\"cc\":\"100000099\",\"idRol\":" + f.rolAbogado().getId()
                + ",\"telefono\":\"3000000099\",\"fechaNacimiento\":\"1990-01-01\","
                + "\"idFirma\":" + f.firmaA().getId() + "}";
        assertEquals(HttpStatus.FORBIDDEN,
                postJson("/api/personas", token, personaJson).getStatusCode());
        // PENDIENTE-P0: el alta de abogado y de equipo todavía no exige
        // admin en el rearmado (AbogadoServiceImpl.guardar y
        // EquipoAbogadoServiceImpl.crearAsignacion no tienen guarda de
        // rol): hoy devuelven 201 y crean el registro. En verde cuando
        // el porte P0 añada la guarda. Se usan personas sin registro
        // previo para que el 201 de hoy no contamine otros tests.
        String abogadoJson = "{\"idPersona\":" + f.personaAlta().getId()
                + ",\"idFirma\":" + f.firmaA().getId()
                + ",\"idTipoAbogado\":" + f.tipoAbogado().getId()
                + ",\"tarjeta_Profesional\":\"TP-INTRUSA\"}";
        assertEquals(HttpStatus.FORBIDDEN,
                postJson("/api/abogados", token, abogadoJson).getStatusCode());
        String equipoJson = "{\"idAbogado\":" + f.abogadoA().getId()
                + ",\"idPersona\":" + f.personaAlta().getId()
                + ",\"idTipoRelacion\":" + f.tipoRelacionEquipo().getId() + "}";
        assertEquals(HttpStatus.FORBIDDEN,
                postJson("/api/equipo-abogados", token, equipoJson).getStatusCode());
    }

    // ---------- 6. No registrarse sobre el idPersona de otro ----------

    @Test
    void t06_autenticado_noSeRegistraSobreIdPersonaDeOtro() {
        var f = fixture();
        // El registro es solo-admin: un no-admin recibe 403 aunque el
        // idPersona sea de otra persona, y sin autenticar también 403
        // (AuthServiceImpl.registrar deniega sin sesión con
        // SecurityException; no hay 401 en esta ruta).
        String body = "{\"idPersona\":" + f.personaB().getId()
                + ",\"correo\":\"a4-intruso-registro@ejemplo.test\","
                + "\"password\":\"Contrasena-A4-123\"}";
        assertEquals(HttpStatus.FORBIDDEN,
                postJson("/api/auth/register", tokenA(), body).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN,
                postJson("/api/auth/register", null, body).getStatusCode());
        assertFalse(loginRepository.existsByCorreo("a4-intruso-registro@ejemplo.test"));

        // Control positivo: la admin de la firma A sí registra un login
        // para una persona de su firma.
        String altaAdmin = "{\"idPersona\":" + f.personaSinLogin().getId()
                + ",\"correo\":\"a4-sin-login@ejemplo.test\","
                + "\"password\":\"Contrasena-A4-123\"}";
        assertEquals(HttpStatus.CREATED,
                postJson("/api/auth/register", tokenAdmin(), altaAdmin).getStatusCode());
        assertTrue(loginRepository.existsByCorreo("a4-sin-login@ejemplo.test"));
    }

    // ---------- 7. No cambia su propio rol ni reactiva cuentas ----------

    @Test
    void t07_usuario_noCambiaSuRolNiReactivaCuentaDesactivada() {
        var f = fixture();
        String token = tokenA();
        // Cambiar el propio rol a admin: 403 (guarda de cambio de rol).
        String personaJson = "{\"nombre\":\"Ana\",\"apellido\":\"Ficticia A\","
                + "\"cc\":\"100000001\",\"idRol\":" + f.rolAdmin().getId()
                + ",\"telefono\":\"3000000000\",\"fechaNacimiento\":\"1990-01-01\"}";
        assertEquals(HttpStatus.FORBIDDEN,
                putJson("/api/personas/" + f.personaA().getId(), token, personaJson)
                        .getStatusCode());
        // Reactivar una cuenta desactivada: solo admin (403).
        assertEquals(HttpStatus.FORBIDDEN,
                patchSinBody("/api/personas/" + f.personaDesactivada().getId()
                        + "/reactivar", token).getStatusCode());
        assertFalse(personaRepository.findById(f.personaDesactivada().getId())
                .orElseThrow().getActivo());
        // Y su propio rol sigue siendo ABOGADO (puede seguir entrando como tal).
        assertEquals(HttpStatus.OK, get("/api/auth/me", token).getStatusCode());
        assertTrue(cuerpo(get("/api/auth/me", token)).contains("ABOGADO"));
    }

    // ---------- 8. No auto-autorizarse ni ver pendientes de otra firma ----------

    @Test
    void t08_usuario_noSeAutoAutorizaNiVePendientesDeOtraFirma() {
        var f = fixture();
        String token = tokenA();
        // Vincular sobre un caso de B: 404 neutro (verificarAccesoACaso
        // corre antes que cualquier otra validación). El DTO ya no lleva
        // 'autorizado': el vínculo nace PENDIENTE y lo autoriza un admin
        // o el Principal autorizado.
        String vinculoJson = "{\"idPersona\":" + f.personaA().getId()
                + ",\"idCliente\":" + f.clienteB().getId()
                + ",\"idCaso\":" + f.casoB().getId()
                + ",\"idVinculo\":" + f.vinculoPrincipal().getId() + "}";
        assertEquals(HttpStatus.NOT_FOUND,
                postJson("/api/vinculo-casos", token, vinculoJson).getStatusCode());

        // Nadie se autoriza a sí mismo: A es la titular del pendiente
        // sobre casoA2 y la guarda de auto-gobierno la deniega (403),
        // aunque A sea Principal autorizada de casoA. El pendiente sigue
        // PENDIENTE.
        assertEquals(HttpStatus.FORBIDDEN,
                patchSinBody("/api/vinculo-casos/" + f.pendientePropioA().getId()
                        + "/autorizar", token).getStatusCode());
        assertEquals(EstadoVinculo.PENDIENTE, vinculoCasoRepository
                .findById(f.pendientePropioA().getId()).orElseThrow().getEstado());

        // Pendientes: solo los de la firma del token.
        ResponseEntity<String> pendientes = get("/api/vinculo-casos/pendientes",
                token);
        assertEquals(HttpStatus.OK, pendientes.getStatusCode());
        assertTrue(cuerpo(pendientes).contains("\"id\":" + f.pendienteA().getId() + ","));
        assertTrue(cuerpo(pendientes)
                .contains("\"id\":" + f.pendientePropioA().getId() + ","));
        assertFalse(cuerpo(pendientes).contains("\"id\":" + f.pendienteB().getId() + ","));
    }

    // ---------- 9. Token manipulado / revocado tras logout -> 401 ----------
    // (El subcaso "expirado" está en A4TokenExpiracionIT, con expiración
    // de 1 segundo: en esta clase el access dura 24 h y no se puede
    // esperar a que expire dentro del test.)

    @Test
    void t09_tokenManipuladoORevocado_devuelve401SinDatos() {
        // Login fresco propio: el logout revocará ESTE token, no el
        // token cacheado de la clase (que usan t10–t12).
        String token = login("a4-firma-a@ejemplo.test", PASSWORD);
        assertFalse(token.isBlank());

        // Sin token -> 401.
        assertEquals(HttpStatus.UNAUTHORIZED, get("/api/auth/me", null)
                .getStatusCode());
        // Token manipulado (último carácter cambiado) -> 401, sin datos.
        String manipulado = token.substring(0, token.length() - 1)
                + (token.endsWith("A") ? "B" : "A");
        ResponseEntity<String> resp = get("/api/auth/me", manipulado);
        assertEquals(HttpStatus.UNAUTHORIZED, resp.getStatusCode());
        assertFalse(cuerpo(resp).contains("a4-firma-a@ejemplo.test"));

        // Logout revoca el jti (V6): queda persistido en tokens_revocados.
        ResponseEntity<String> logout = postJson("/api/auth/logout", token, null);
        assertEquals(HttpStatus.OK, logout.getStatusCode());
        String jti = jwtUtil.getJtiFromJwtToken(token);
        assertFalse(jti == null || jti.isBlank());
        assertTrue(tokenRevocadoRepository.existsByJti(jti),
                "El logout debe persistir el jti en tokens_revocados");

        // Reutilizar el token revocado -> 401, sin datos.
        ResponseEntity<String> reutilizado = get("/api/auth/me", token);
        assertEquals(HttpStatus.UNAUTHORIZED, reutilizado.getStatusCode());
        assertFalse(cuerpo(reutilizado).contains("a4-firma-a@ejemplo.test"));

        // Un segundo logout con el mismo token ya no llega al controlador:
        // el filtro lo deja sin autenticar -> 401.
        assertEquals(HttpStatus.UNAUTHORIZED,
                postJson("/api/auth/logout", token, null).getStatusCode());

        // No existe /api/auth/refresh en el modelo Bearer: con token
        // vigente responde 404 (ruta inexistente), no 401 ni 200.
        assertEquals(HttpStatus.NOT_FOUND,
                postJson("/api/auth/refresh", tokenA(), null).getStatusCode());
    }

    // ---------- 10. Subidas peligrosas rechazadas o neutralizadas ----------

    @Test
    void t10_subidasPeligrosas_rechazadasONeutralizadas() {
        var f = fixture();
        String token = tokenA();
        reiniciarContadorStorage();
        String datos = "{\"idCaso\":" + f.casoA().getId()
                + ",\"nombre\":\"Documento A4\",\"descripcion\":\"Prueba\","
                + "\"idTipoDocumento\":" + f.tipoDocumento().getId()
                + ",\"nitFirma\":\"900000001-1\"}";

        // Ejecutable -> 400 (fuera de la lista blanca).
        assertEquals(HttpStatus.BAD_REQUEST,
                subirDocumento(token, datos, "malware.exe",
                        "MZ".getBytes(), "application/octet-stream").getStatusCode());
        // HTML con script -> 400 (fuera de la lista blanca).
        assertEquals(HttpStatus.BAD_REQUEST,
                subirDocumento(token, datos, "pagina.html",
                        "<script>alert(1)</script>".getBytes(), "text/html")
                        .getStatusCode());

        // Nombre con traversal + contenido PDF válido: el servicio real
        // (sin mockear) valida extensión y magic bytes, sanitiza el
        // nombre (sin '..' ni '/') y guarda con prefijo UUID. El nombre
        // original sanitizado queda como sufijo por diseño (B6), así que
        // lo que se comprueba es que la ruta guardada no contiene ".."
        // ni la ruta de traversal original, y que empieza por UUID.
        ResponseEntity<String> ok = subirDocumento(token, datos,
                "../secreto.pdf", "%PDF-1.4 falso".getBytes(), "application/pdf");
        assertEquals(HttpStatus.CREATED, ok.getStatusCode());
        String direccion = extraerCampoJson(cuerpo(ok), "direccion");
        assertFalse(direccion == null || direccion.isBlank());
        assertFalse(direccion.contains(".."),
                "La dirección guardada no debe contener traversal: " + direccion);
        assertFalse(direccion.contains("../secreto.pdf"),
                "El nombre original con traversal nunca se usa tal cual");
        assertTrue(direccion.startsWith("firma_900000001-1/"),
                "El archivo queda en la carpeta de la firma del caso: " + direccion);
        assertTrue(direccion.matches(
                        "firma_900000001-1/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}_.*\\.pdf"),
                "El nombre almacenado lleva prefijo UUID: " + direccion);
        assertTrue(documentoRepository.findAll().stream()
                .anyMatch(d -> direccion.equals(d.getDireccion())));

        // Solo la subida válida llegó al almacenamiento: los dos
        // rechazos se frenaron en la validación, antes de subir nada.
        assertEquals(1, peticionesStoragePost());
        assertEquals(0, peticionesStorageGet());
        assertEquals(0, peticionesStorageDelete());
    }

    // ---------- 11. Límite tras varios logins fallidos ----------

    @Test
    void t11_trasVariosLoginsFallidos_hayLimite429() {
        // PENDIENTE-P0: el bloqueo por CUENTA (5 fallidos en 15 min ->
        // 429 en el 6º aunque la clave sea correcta) todavía no existe
        // en el rearmado: hoy solo hay rate limit por IP (10/min,
        // RateLimitLoginFilter). Con 6 intentos en esta clase el límite
        // por IP no se alcanza, así que el 6º intento hoy devuelve 200.
        // En verde cuando el porte P0 añada el bloqueo por cuenta.
        String correo = "a4-bloqueo@ejemplo.test";
        for (int i = 0; i < 5; i++) {
            ResponseEntity<String> fallo = postJson("/api/auth/login", null,
                    "{\"correo\":\"" + correo + "\",\"password\":\"ClaveIncorrecta-1\"}");
            assertEquals(HttpStatus.UNAUTHORIZED, fallo.getStatusCode());
        }
        // El sexto intento (incluso con la clave correcta) ya está bloqueado.
        ResponseEntity<String> bloqueado = postJson("/api/auth/login", null,
                "{\"correo\":\"" + correo + "\",\"password\":\"" + PASSWORD + "\"}");
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, bloqueado.getStatusCode());
        // El bloqueo es por cuenta: otro usuario sigue entrando.
        assertEquals(HttpStatus.OK,
                postJson("/api/auth/login", null,
                        "{\"correo\":\"a4-firma-a@ejemplo.test\",\"password\":\""
                                + PASSWORD + "\"}").getStatusCode());
    }

    // ---------- 12. existe-correo sin autenticación no revela nada ----------

    @Test
    void t12_existeCorreoSinAutenticacion_noRevelaSiExiste() {
        // PENDIENTE-P0: existe-correo todavía no es solo-admin en el
        // rearmado (AuthServiceImpl.existeCorreo responde 200 false a
        // un no-admin). La semántica objetivo es 403 para no-admin y
        // 401 sin autenticación, sin oráculo en ningún caso.
        String correo = "a4-firma-a@ejemplo.test";
        ResponseEntity<String> sinAuth = get("/api/auth/existe-correo/" + correo, null);
        assertEquals(HttpStatus.UNAUTHORIZED, sinAuth.getStatusCode());
        assertFalse(cuerpo(sinAuth).contains("true"));
        // Tampoco un no-admin: existe-correo es solo-admin.
        assertEquals(HttpStatus.FORBIDDEN,
                get("/api/auth/existe-correo/" + correo, tokenA()).getStatusCode());
        // Y para un correo inexistente la respuesta sin auth es idéntica
        // (misma 401): no hay oráculo para enumerar correos.
        ResponseEntity<String> inexistente = get(
                "/api/auth/existe-correo/no-existe@ejemplo.test", null);
        assertEquals(HttpStatus.UNAUTHORIZED, inexistente.getStatusCode());
        // Control positivo: un admin sí obtiene el valor real.
        assertEquals("true",
                cuerpo(get("/api/auth/existe-correo/" + correo, tokenAdmin())).trim());
        assertEquals("false",
                cuerpo(get("/api/auth/existe-correo/no-existe@ejemplo.test",
                        tokenAdmin())).trim());
    }
}
