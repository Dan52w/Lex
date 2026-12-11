package com.example.lexcloud.security;

import com.example.lexcloud.entidades.Abogado;
import com.example.lexcloud.entidades.Agenda;
import com.example.lexcloud.entidades.Caso;
import com.example.lexcloud.entidades.Cliente;
import com.example.lexcloud.entidades.Documento;
import com.example.lexcloud.entidades.Estado;
import com.example.lexcloud.entidades.EstadoVinculo;
import com.example.lexcloud.entidades.Firma;
import com.example.lexcloud.entidades.Historial_Cambio;
import com.example.lexcloud.entidades.Login;
import com.example.lexcloud.entidades.Persona;
import com.example.lexcloud.entidades.Rol;
import com.example.lexcloud.entidades.Subtipo_Caso;
import com.example.lexcloud.entidades.Tipo_Abogado;
import com.example.lexcloud.entidades.Tipo_Agenda;
import com.example.lexcloud.entidades.Tipo_Cliente;
import com.example.lexcloud.entidades.Tipo_Documento;
import com.example.lexcloud.entidades.Tipo_Relacion_Equipo;
import com.example.lexcloud.entidades.Vinculo;
import com.example.lexcloud.entidades.Vinculo_Caso;
import com.example.lexcloud.repositorios.Abogado_Repository;
import com.example.lexcloud.repositorios.Agenda_Repository;
import com.example.lexcloud.repositorios.Caso_Repository;
import com.example.lexcloud.repositorios.Cliente_Repository;
import com.example.lexcloud.repositorios.Documento_Repository;
import com.example.lexcloud.repositorios.Estado_Repository;
import com.example.lexcloud.repositorios.Firma_Repository;
import com.example.lexcloud.repositorios.HistorialCambio_Repository;
import com.example.lexcloud.repositorios.Login_Repository;
import com.example.lexcloud.repositorios.Persona_Repository;
import com.example.lexcloud.repositorios.Rol_Repository;
import com.example.lexcloud.repositorios.SubtipoCaso_Repository;
import com.example.lexcloud.repositorios.TipoAbogado_Repository;
import com.example.lexcloud.repositorios.TipoAgenda_Repository;
import com.example.lexcloud.repositorios.TipoCliente_Repository;
import com.example.lexcloud.repositorios.TipoDocumento_Repository;
import com.example.lexcloud.repositorios.TipoRelacionEquipo_Repository;
import com.example.lexcloud.repositorios.VinculoCaso_Repository;
import com.example.lexcloud.repositorios.Vinculo_Repository;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.core.io.ByteArrayResource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Base común de la suite A4 reescrita para el modelo rearmado
 * (Bearer + {@code jti} + revocación V6). Ver
 * {@code ~/workspace/lexcloud-fdfb198/fusion-fase1-a4.md}.
 *
 * <p>Diferencias con la base del snapshot ({@code respaldo-p0-p1}):
 * <ul>
 *   <li>Auth por header {@code Authorization: Bearer} (sin cookies,
 *       sin {@code /api/auth/refresh}). El login devuelve el token en el
 *       cuerpo ({@code AuthResponseDTO.token}) y cada test lo reutiliza
 *       desde la caché ({@link #tokenA()} / {@link #tokenAdmin()}).</li>
 *   <li>Testcontainers 2.x (lo que gestiona Spring Boot 4): artefactos
 *       renombrados ({@code testcontainers-postgresql},
 *       {@code testcontainers-junit-jupiter}) y
 *       {@code org.testcontainers.postgresql.PostgreSQLContainer}
 *       (ya no genérico).</li>
 *   <li>Spring Boot 4: {@code TestRestTemplate} vive en
 *       {@code org.springframework.boot.resttestclient} y exige
 *       {@code @AutoConfigureTestRestTemplate}; {@code flyway-core}
 *       solo ya NO auto-configura Flyway, por eso el build añade
 *       {@code spring-boot-starter-flyway} en alcance test (el main
 *       sigue necesitándolo para los arranques reales).</li>
 *   <li>Flyway V1–V6 reales, ruta {@code classpath:db/migrations}
 *       (plural, como el rearmado; el snapshot usaba
 *       {@code classpath:db/migration}).</li>
 *   <li>El almacenamiento real ({@code FileStorageServiceImpl}) sube a
 *       Supabase por HTTP: para no tocar ningún servicio externo, la
 *       base levanta un stub HTTP local (JDK, sin dependencias) y
 *       apunta {@code supabase.storage.url} a él. La validación
 *       (lista blanca, magic bytes, nombre UUID) es código real; solo
 *       el transporte HTTP va al stub. El stub cuenta las peticiones
 *       para probar que un intento denegado no toca el storage.</li>
 *   <li>Dos bases por ejecución (una por clase de test) dentro de un
 *       único contenedor compartido, para que la siembra de una clase
 *       no colisione con la de la otra.</li>
 * </ul>
 *
 * <p><b>Presupuesto de logins (rate limit por IP, 10/min).</b> Todas las
 * peticiones de la suite salen de 127.0.0.1, así que comparten el
 * contador de {@code RateLimitLoginFilter}. La suite está diseñada para
 * hacer como máximo 10 POST a {@code /api/auth/login} por clase
 * (2 logins cacheados + 1 fresco de t09 + 6 de t11 + 1 de
 * re-comprobación en t11). No añadir logins a esta clase sin revisar
 * ese presupuesto: el intento 11 en la misma ventana da 429.
 *
 * <p><b>Modo local (sin Docker).</b> Con
 * {@code -Dlexcloud.test.postgres=local} no se levanta contenedor: se
 * usan las bases {@code lexcloud_test_a4} y
 * {@code lexcloud_test_a4_exp} en el Postgres local (5432), que se
 * borran y recrean en cada ejecución. Requiere
 * {@code -Dlexcloud.test.user} y {@code -Dlexcloud.test.password}.
 *
 * <p>Todos los datos sembrados son ficticios (correos .test, NIT y
 * radicados inventados, nombres de ejemplo). Nunca se toca ninguna
 * base real.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        // Secreto SOLO de test (>= 32 bytes para HS256). Nunca un secreto real.
        "lexcloud.jwt.secret=a4-solo-test-secreto-de-al-menos-32-bytes-0123456789",
        // Clave ficticia de Storage: el stub local no la valida.
        "supabase.storage.key=a4-test-dummy-key"
})
@AutoConfigureTestRestTemplate
abstract class A4BaseIT {

    // ---------- Infraestructura de test: Postgres + stub de Storage ----------

    /** {@code -Dlexcloud.test.postgres=local} usa Postgres local en vez de Testcontainers. */
    static final boolean MODO_LOCAL =
            "local".equals(System.getProperty("lexcloud.test.postgres", "testcontainers"));

    static final PostgreSQLContainer CONTENEDOR;
    static final String URL_BASE_JDBC;
    static final String USUARIO_BD;
    static final String CLAVE_BD;

    /** Base de la clase principal (t01–t12). */
    static final String BD_SEGURIDAD = "a4_security";
    /** Base de la clase de expiración (t09 expirado). */
    static final String BD_EXPIRACION = "a4_expiracion";

    private static HttpServer storageStub;
    private static final AtomicLong STORAGE_POST = new AtomicLong();
    private static final AtomicLong STORAGE_GET = new AtomicLong();
    private static final AtomicLong STORAGE_DELETE = new AtomicLong();

    static {
        try {
            if (MODO_LOCAL) {
                CONTENEDOR = null;
                URL_BASE_JDBC = "jdbc:postgresql://localhost:5432/";
                USUARIO_BD = System.getProperty("lexcloud.test.user", "postgres");
                CLAVE_BD = System.getProperty("lexcloud.test.password", "");
                if (CLAVE_BD.isBlank()) {
                    throw new IllegalStateException(
                            "Modo local: falta -Dlexcloud.test.password (usuario de Postgres local).");
                }
                prepararBaseLocal("lexcloud_test_a4");
                prepararBaseLocal("lexcloud_test_a4_exp");
            } else {
                CONTENEDOR = new PostgreSQLContainer("postgres:16");
                CONTENEDOR.start();
                URL_BASE_JDBC = "jdbc:postgresql://" + CONTENEDOR.getHost()
                        + ":" + CONTENEDOR.getMappedPort(5432) + "/";
                USUARIO_BD = CONTENEDOR.getUsername();
                CLAVE_BD = CONTENEDOR.getPassword();
                prepararBase("a4_security");
                prepararBase("a4_expiracion");
                Runtime.getRuntime().addShutdownHook(new Thread(CONTENEDOR::stop));
            }
            iniciarStorageStub();
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo preparar la infraestructura A4", e);
        }
    }

    /** Crea la base si no existe (ignora "ya existe"). Contenedor: la BD nace vacía. */
    private static void prepararBase(String nombre) throws SQLException {
        try (Connection conn = DriverManager.getConnection(URL_BASE_JDBC + "postgres",
                USUARIO_BD, CLAVE_BD);
             Statement st = conn.createStatement()) {
            st.execute("CREATE DATABASE \"" + nombre + "\"");
        } catch (SQLException e) {
            if (!"42P04".equals(e.getSQLState())) { // duplicate_database
                throw e;
            }
        }
    }

    /** Local: borra y recrea la base, para que la siembra fija no colisione entre ejecuciones. */
    private static void prepararBaseLocal(String nombre) throws SQLException {
        try (Connection conn = DriverManager.getConnection(URL_BASE_JDBC + "postgres",
                USUARIO_BD, CLAVE_BD);
             Statement st = conn.createStatement()) {
            st.execute("DROP DATABASE IF EXISTS \"" + nombre + "\"");
            st.execute("CREATE DATABASE \"" + nombre + "\"");
        }
    }

    /**
     * Stub HTTP local que sustituye a Supabase Storage. Responde 200 a
     * POST/GET/DELETE y cuenta las peticiones por método. El servicio real
     * ({@code FileStorageServiceImpl}) construye la URL como
     * {@code supabase.storage.url + rutaVirtual}, así que basta con
     * apuntar esa propiedad aquí.
     */
    private static void iniciarStorageStub() throws IOException {
        storageStub = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        storageStub.createContext("/", intercambio -> {
            try {
                intercambio.getRequestBody().readAllBytes(); // drenar el cuerpo
                switch (intercambio.getRequestMethod()) {
                    case "POST" -> STORAGE_POST.incrementAndGet();
                    case "GET" -> STORAGE_GET.incrementAndGet();
                    case "DELETE" -> STORAGE_DELETE.incrementAndGet();
                    default -> { }
                }
                byte[] respuesta = "{}".getBytes(StandardCharsets.UTF_8);
                intercambio.getResponseHeaders().set("Content-Type", "application/json");
                intercambio.sendResponseHeaders(200, respuesta.length);
                try (var out = intercambio.getResponseBody()) {
                    out.write(respuesta);
                }
            } finally {
                intercambio.close();
            }
        });
        storageStub.setExecutor(null);
        storageStub.start();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> storageStub.stop(0)));
    }

    static String urlStorageStub() {
        return "http://127.0.0.1:" + storageStub.getAddress().getPort() + "/";
    }

    static long peticionesStoragePost() {
        return STORAGE_POST.get();
    }

    static long peticionesStorageGet() {
        return STORAGE_GET.get();
    }

    static long peticionesStorageDelete() {
        return STORAGE_DELETE.get();
    }

    static void reiniciarContadorStorage() {
        STORAGE_POST.set(0);
        STORAGE_GET.set(0);
        STORAGE_DELETE.set(0);
    }

    /**
     * Propiedades de BD + Storage para una clase de test. Cada subclase
     * la llama desde su propio {@code @DynamicPropertySource} con su
     * base ({@link #BD_SEGURIDAD} o {@link #BD_EXPIRACION}).
     */
    static void registrarPropiedades(DynamicPropertyRegistry registry, String baseDatos) {
        String bd = MODO_LOCAL
                ? (BD_EXPIRACION.equals(baseDatos) ? "lexcloud_test_a4_exp" : "lexcloud_test_a4")
                : baseDatos;
        registry.add("spring.datasource.url", () -> URL_BASE_JDBC + bd);
        registry.add("spring.datasource.username", () -> USUARIO_BD);
        registry.add("spring.datasource.password", () -> CLAVE_BD);
        // El esquema lo gobierna Flyway (V1–V6 en BD vacía; en base
        // existente se usaría baseline-on-migrate=true, pero aquí la BD
        // nace vacía en cada ejecución).
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.flyway.locations", () -> "classpath:db/migrations");
        registry.add("spring.flyway.baseline-on-migrate", () -> "false");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("supabase.storage.url", A4BaseIT::urlStorageStub);
    }

    @LocalServerPort
    int puerto;

    @Autowired
    TestRestTemplate rest;

    @Autowired
    Rol_Repository rolRepository;
    @Autowired
    Firma_Repository firmaRepository;
    @Autowired
    Persona_Repository personaRepository;
    @Autowired
    Login_Repository loginRepository;
    @Autowired
    Abogado_Repository abogadoRepository;
    @Autowired
    Cliente_Repository clienteRepository;
    @Autowired
    Caso_Repository casoRepository;
    @Autowired
    Estado_Repository estadoRepository;
    @Autowired
    SubtipoCaso_Repository subtipoRepository;
    @Autowired
    TipoCliente_Repository tipoClienteRepository;
    @Autowired
    TipoDocumento_Repository tipoDocumentoRepository;
    @Autowired
    TipoAgenda_Repository tipoAgendaRepository;
    @Autowired
    TipoAbogado_Repository tipoAbogadoRepository;
    @Autowired
    TipoRelacionEquipo_Repository tipoRelacionEquipoRepository;
    @Autowired
    Vinculo_Repository vinculoRepository;
    @Autowired
    VinculoCaso_Repository vinculoCasoRepository;
    @Autowired
    Documento_Repository documentoRepository;
    @Autowired
    Agenda_Repository agendaRepository;
    @Autowired
    HistorialCambio_Repository historialRepository;

    static final String PASSWORD = "Contrasena-A4-123";
    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();

    /** Siembra ficticia compartida. Devuelve los ids que usan los tests. */
    record Fixture(
            Rol rolAbogado, Rol rolAdmin,
            Firma firmaA, Firma firmaB,
            Persona personaA, Persona personaB, Persona personaB2,
            Persona personaBloqueo, Persona personaDesactivada,
            Persona personaAdminA, Persona personaSinLogin, Persona personaAlta,
            Abogado abogadoA, Abogado abogadoB, Abogado abogadoAdminA,
            Cliente clienteA, Cliente clienteB,
            Caso casoA, Caso casoB, Caso casoA2,
            Documento documentoB,
            Agenda agendaB,
            Historial_Cambio historialB,
            Vinculo_Caso principalA, Vinculo_Caso principalB,
            Vinculo_Caso pendienteA, Vinculo_Caso pendienteB,
            Vinculo_Caso pendientePropioA,
            Tipo_Documento tipoDocumento,
            Tipo_Agenda tipoAgenda,
            Tipo_Relacion_Equipo tipoRelacionEquipo,
            Vinculo vinculoPrincipal, Vinculo vinculoSinVinculo,
            Estado estadoSinDefinir, Subtipo_Caso subtipoRaiz,
            Tipo_Abogado tipoAbogado, Tipo_Cliente tipoCliente,
            Caso casoRaiz) {
    }

    private Fixture fixture;

    Fixture fixture() {
        return fixture;
    }

    /**
     * Siembra completa. Cada subclase la llama desde su propio @BeforeAll.
     *
     * <p>Adaptada al esquema V1–V6: los roles ADMINISTRADOR y SUPER_ADMIN
     * vienen sembrados por V4/V5 (se buscan, no se crean); las personas
     * llevan {@code personas.id_firma} (V5) además del registro de
     * abogado; los vínculos usan el estado {@code EstadoVinculo} (V4) en
     * vez del antiguo flag {@code autorizado}; el vínculo 'Principal' es
     * único por caso (trigger V4), así que los pendientes usan el tipo
     * 'SIN VÍNCULO'.
     */
    void sembrarFixture() {
        // Roles: ABOGADO se crea; ADMINISTRADOR (V4) y SUPER_ADMIN (V5)
        // ya existen por migración.
        Rol rolAbogado = new Rol();
        rolAbogado.setNombre("ABOGADO");
        rolAbogado.setEsAdmin(false);
        rolAbogado = rolRepository.save(rolAbogado);
        Rol rolAdmin = rolRepository.findByNombre("ADMINISTRADOR").orElseThrow();
        rolRepository.findByNombre("SUPER_ADMIN").orElseThrow();

        Firma firmaA = nuevaFirma("Firma Ficticia A", "900000001-1");
        Firma firmaB = nuevaFirma("Firma Ficticia B", "900000002-2");

        Tipo_Abogado tipoAbogado = new Tipo_Abogado();
        tipoAbogado.setNombre("Litigante Ficticio");
        tipoAbogado = tipoAbogadoRepository.save(tipoAbogado);

        Persona personaA = nuevaPersona("Ana", "Ficticia A", "100000001", rolAbogado,
                firmaA.getId(), "a4-firma-a@ejemplo.test");
        Persona personaB = nuevaPersona("Bruno", "Ficticio B", "100000002", rolAbogado,
                firmaB.getId(), "a4-firma-b@ejemplo.test");
        Persona personaB2 = nuevaPersona("Beatriz", "Ficticia B2", "100000003", rolAbogado,
                firmaB.getId(), "a4-firma-b2@ejemplo.test");
        Persona personaBloqueo = nuevaPersona("Bloqueo", "Ficticio", "100000004", rolAbogado,
                firmaB.getId(), "a4-bloqueo@ejemplo.test");
        Persona personaDesactivada = nuevaPersona("Desactivada", "Ficticia", "100000005",
                rolAbogado, firmaA.getId(), null);
        personaDesactivada.setActivo(false);
        personaDesactivada = personaRepository.save(personaDesactivada);
        // Admin de firma A (para los controles positivos de t06/t12).
        Persona personaAdminA = nuevaPersona("Adriana", "Admin A", "100000006", rolAdmin,
                firmaA.getId(), "a4-admin-a@ejemplo.test");
        // Sin login todavía: t06 la registra por vía admin.
        Persona personaSinLogin = nuevaPersona("Sinlogin", "Ficticia", "100000007",
                rolAbogado, firmaA.getId(), null);
        // Sin login ni registro de abogado: t05 intenta darle de alta.
        Persona personaAlta = nuevaPersona("Alta", "Ficticia", "100000008",
                rolAbogado, firmaA.getId(), null);

        Abogado abogadoA = nuevoAbogado(personaA, firmaA, tipoAbogado, "TP-FICTICIA-A");
        Abogado abogadoB = nuevoAbogado(personaB, firmaB, tipoAbogado, "TP-FICTICIA-B");
        Abogado abogadoAdminA = nuevoAbogado(personaAdminA, firmaA, tipoAbogado,
                "TP-FICTICIA-ADMIN-A");

        Tipo_Cliente tipoCliente = tipoClienteRepository.findByNombre("Natural")
                .orElseThrow();
        Cliente clienteA = nuevoCliente(firmaA, tipoCliente, "900000001",
                "Cliente Ficticio A", "a4-cliente-a@ejemplo.test");
        Cliente clienteB = nuevoCliente(firmaB, tipoCliente, "900000002",
                "Cliente Ficticio B", "a4-cliente-b@ejemplo.test");

        Caso casoRaiz = casoRepository.findAll().stream()
                .filter(c -> "CASO MAESTRO SISTEMA".equals(c.getTitulo()))
                .findFirst().orElseThrow();
        Estado estado = estadoRepository.findByNombre("SIN DEFINIR").orElseThrow();
        Subtipo_Caso subtipo = subtipoRepository.findByNombreIgnoreCase("RAÍZ").orElseThrow();
        Vinculo vinculoPrincipal = vinculoRepository.findByNombre("Principal").orElseThrow();
        Vinculo vinculoSinVinculo = vinculoRepository.findByNombre("SIN VÍNCULO").orElseThrow();

        Caso casoA = nuevoCaso(firmaA, estado, subtipo, casoRaiz,
                "Caso Ficticio A", 9000000001L);
        Caso casoB = nuevoCaso(firmaB, estado, subtipo, casoRaiz,
                "Caso Ficticio B", 9000000002L);
        // Segundo caso de la firma A, sin Principal: su único vínculo es
        // el pendiente de la propia A (para probar la auto-autorización).
        Caso casoA2 = nuevoCaso(firmaA, estado, subtipo, casoRaiz,
                "Caso Ficticio A2", 9000000003L);

        // Un solo 'Principal' por caso (trigger V4): el creador autoriza
        // su propio vínculo al radicar. Los pendientes usan 'SIN VÍNCULO'.
        Vinculo_Caso principalA = nuevoVinculo(personaA, clienteA, casoA,
                vinculoPrincipal, EstadoVinculo.AUTORIZADO);
        Vinculo_Caso principalB = nuevoVinculo(personaB, clienteB, casoB,
                vinculoPrincipal, EstadoVinculo.AUTORIZADO);
        Vinculo_Caso pendienteA = nuevoVinculo(personaBloqueo, clienteA, casoA,
                vinculoSinVinculo, EstadoVinculo.PENDIENTE);
        Vinculo_Caso pendienteB = nuevoVinculo(personaB2, clienteB, casoB,
                vinculoSinVinculo, EstadoVinculo.PENDIENTE);
        // Pendiente de la propia A sobre casoA2: A es su titular y la
        // guarda de auto-gobierno la deniega antes de mirar si es
        // Principal del caso ("No puede gestionar su propio vínculo").
        Vinculo_Caso pendientePropioA = nuevoVinculo(personaA, clienteA, casoA2,
                vinculoSinVinculo, EstadoVinculo.PENDIENTE);

        Tipo_Documento tipoDocumento = new Tipo_Documento();
        tipoDocumento.setNombre("Prueba Ficticia");
        tipoDocumento = tipoDocumentoRepository.save(tipoDocumento);

        Documento documentoB = new Documento();
        documentoB.setNombre("Documento Ficticio B");
        documentoB.setDescripcion("Documento de prueba, firma B");
        documentoB.setDireccion("firma_B/a4-documento-ficticio-b.pdf");
        documentoB.setTamanio(1234L);
        documentoB.setCaso(casoB);
        documentoB.setTipo_Documento(tipoDocumento);
        documentoB = documentoRepository.save(documentoB);

        Tipo_Agenda tipoAgenda = new Tipo_Agenda();
        tipoAgenda.setNombre("Audiencia Ficticia");
        tipoAgenda = tipoAgendaRepository.save(tipoAgenda);

        Agenda agendaB = new Agenda();
        agendaB.setActiva(true);
        agendaB.setDescripcion("Audiencia ficticia B");
        agendaB.setFechaExp(java.time.LocalDateTime.of(2099, 1, 1, 10, 0));
        agendaB.setAbogado(abogadoB);
        agendaB.setTipo_Agenda(tipoAgenda);
        agendaB.setCaso(casoB);
        agendaB = agendaRepository.save(agendaB);

        Historial_Cambio historialB = new Historial_Cambio();
        historialB.setFecha(LocalDate.now());
        historialB.setDescripcion("Hito ficticio B");
        historialB.setCaso(casoB);
        historialB.setPersona(personaB);
        historialB = historialRepository.save(historialB);

        Tipo_Relacion_Equipo tipoRelacionEquipo = tipoRelacionEquipoRepository
                .findByNombre("Secretario(a)").orElseThrow();

        fixture = new Fixture(rolAbogado, rolAdmin, firmaA, firmaB, personaA, personaB,
                personaB2, personaBloqueo, personaDesactivada, personaAdminA,
                personaSinLogin, personaAlta, abogadoA, abogadoB, abogadoAdminA,
                clienteA, clienteB, casoA, casoB, casoA2, documentoB, agendaB, historialB,
                principalA, principalB, pendienteA, pendienteB, pendientePropioA,
                tipoDocumento, tipoAgenda, tipoRelacionEquipo, vinculoPrincipal,
                vinculoSinVinculo, estado, subtipo, tipoAbogado, tipoCliente, casoRaiz);
    }

    private Firma nuevaFirma(String nombre, String nit) {
        Firma firma = new Firma();
        firma.setNombre(nombre);
        firma.setNit(nit);
        firma.setIntegrante(1);
        return firmaRepository.save(firma);
    }

    private Persona nuevaPersona(String nombre, String apellido, String cc, Rol rol,
                                 Integer idFirma, String correo) {
        Persona persona = new Persona();
        persona.setNombre(nombre);
        persona.setApellido(apellido);
        persona.setCc(cc);
        persona.setRol(rol);
        persona.setIdFirma(idFirma);
        persona.setTelefono("3000000000");
        persona.setFechaNacimiento(LocalDate.of(1990, 1, 1));
        persona.setActivo(true);
        persona = personaRepository.save(persona);
        if (correo != null) {
            Login login = new Login();
            login.setPersona(persona);
            login.setCorreo(correo);
            login.setPassword(ENCODER.encode(PASSWORD));
            loginRepository.save(login);
        }
        return persona;
    }

    private Abogado nuevoAbogado(Persona persona, Firma firma, Tipo_Abogado tipo,
                                 String tarjeta) {
        Abogado abogado = new Abogado();
        abogado.setPersona(persona);
        abogado.setFirma(firma);
        abogado.setTipo_Abogado(tipo);
        abogado.setTarjeta_Profesional(tarjeta);
        abogado.setActivo(true);
        return abogadoRepository.save(abogado);
    }

    private Cliente nuevoCliente(Firma firma, Tipo_Cliente tipo, String identificacion,
                                 String nombres, String correo) {
        Cliente cliente = new Cliente();
        cliente.setFirma(firma);
        cliente.setTipoCliente(tipo);
        cliente.setIdentificacion(identificacion);
        cliente.setNombres(nombres);
        cliente.setPrimerApellido("Ficticio");
        cliente.setFechaNacimiento(LocalDate.of(1985, 5, 5));
        cliente.setTelefonoMovil("3000000001");
        cliente.setCorreo(correo);
        cliente.setActivo(true);
        return clienteRepository.save(cliente);
    }

    private Caso nuevoCaso(Firma firma, Estado estado, Subtipo_Caso subtipo,
                           Caso padre, String titulo, long radicadoBase) {
        Caso caso = new Caso();
        caso.setTitulo(titulo);
        caso.setDescripcion("Caso ficticio de prueba A4");
        caso.setFecha_Inicio(LocalDate.now());
        caso.setActivo(true);
        caso.setRadicadoInterno(String.format("%010d", radicadoBase));
        caso.setRadicadoJudicial(String.format("%023d", radicadoBase));
        caso.setEstado(estado);
        caso.setSubtipo_Caso(subtipo);
        caso.setFirma(firma);
        caso.setCasoPadre(padre);
        return casoRepository.save(caso);
    }

    private Vinculo_Caso nuevoVinculo(Persona persona, Cliente cliente, Caso caso,
                                      Vinculo vinculo, EstadoVinculo estado) {
        Vinculo_Caso vc = new Vinculo_Caso();
        vc.setPersonaFirma(persona);
        vc.setCliente(cliente);
        vc.setCaso(caso);
        vc.setVinculo(vinculo);
        vc.setEstado(estado);
        return vinculoCasoRepository.save(vc);
    }

    // ---------- Cliente HTTP real con Bearer ----------

    /** Login real; devuelve el token Bearer (campo {@code token} del cuerpo). */
    String login(String correo, String password) {
        String body = "{\"correo\":\"" + correo + "\",\"password\":\"" + password + "\"}";
        ResponseEntity<String> resp = rest.exchange(url("/api/auth/login"),
                HttpMethod.POST, json(body), String.class);
        if (!resp.getStatusCode().is2xxSuccessful()) {
            throw new IllegalStateException("Login falló para " + correo
                    + " con status " + resp.getStatusCode());
        }
        String token = extraerCampoJson(cuerpo(resp), "token");
        if (token == null || token.isBlank()) {
            throw new IllegalStateException("Login sin token para " + correo);
        }
        return token;
    }

    /** Token de A (abogado, firma A), con caché por clase: un solo login. */
    private String tokenA;

    protected String tokenA() {
        if (tokenA == null) {
            tokenA = login("a4-firma-a@ejemplo.test", PASSWORD);
        }
        return tokenA;
    }

    /** Token de la admin de la firma A, con caché por clase: un solo login. */
    private String tokenAdmin;

    protected String tokenAdmin() {
        if (tokenAdmin == null) {
            tokenAdmin = login("a4-admin-a@ejemplo.test", PASSWORD);
        }
        return tokenAdmin;
    }

    /** Extrae un campo string de un JSON plano (sin depender de la versión de Jackson). */
    static String extraerCampoJson(String json, String campo) {
        if (json == null) {
            return null;
        }
        String clave = "\"" + campo + "\":\"";
        int inicio = json.indexOf(clave);
        if (inicio < 0) {
            return null;
        }
        inicio += clave.length();
        int fin = json.indexOf('"', inicio);
        return fin < 0 ? null : json.substring(inicio, fin);
    }

    String url(String ruta) {
        return "http://localhost:" + puerto + ruta;
    }

    HttpEntity<String> json(String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(body, headers);
    }

    HttpEntity<String> conToken(String token) {
        return conToken(token, null);
    }

    HttpEntity<String> conToken(String token, String body) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null && !token.isBlank()) {
            headers.setBearerAuth(token);
        }
        if (body != null) {
            headers.setContentType(MediaType.APPLICATION_JSON);
        }
        return new HttpEntity<>(body, headers);
    }

    ResponseEntity<String> get(String ruta, String token) {
        return rest.exchange(url(ruta), HttpMethod.GET, conToken(token), String.class);
    }

    ResponseEntity<String> postJson(String ruta, String token, String body) {
        return rest.exchange(url(ruta), HttpMethod.POST, conToken(token, body),
                String.class);
    }

    ResponseEntity<String> putJson(String ruta, String token, String body) {
        return rest.exchange(url(ruta), HttpMethod.PUT, conToken(token, body),
                String.class);
    }

    ResponseEntity<String> patchSinBody(String ruta, String token) {
        return rest.exchange(url(ruta), HttpMethod.PATCH, conToken(token),
                String.class);
    }

    ResponseEntity<String> delete(String ruta, String token) {
        return rest.exchange(url(ruta), HttpMethod.DELETE, conToken(token),
                String.class);
    }

    String cuerpo(ResponseEntity<String> resp) {
        return resp.getBody() == null ? "" : resp.getBody();
    }

    /**
     * Subida multipart real a {@code POST /api/documentos}: parte
     * {@code datos} (JSON) + parte {@code archivo} (con su Content-Type
     * explícito, porque la validación real lo comprueba contra la
     * extensión).
     */
    ResponseEntity<String> subirDocumento(String token, String datosJson,
                                          String nombreArchivo, byte[] contenido,
                                          String contentType) {
        HttpHeaders datosHeaders = new HttpHeaders();
        datosHeaders.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<String> datosPart = new HttpEntity<>(datosJson, datosHeaders);
        ByteArrayResource archivoPart = new ByteArrayResource(contenido) {
            @Override
            public String getFilename() {
                return nombreArchivo;
            }
        };
        HttpHeaders archivoHeaders = new HttpHeaders();
        if (contentType != null) {
            archivoHeaders.setContentType(MediaType.parseMediaType(contentType));
        }
        HttpEntity<ByteArrayResource> archivoEntity =
                new HttpEntity<>(archivoPart, archivoHeaders);
        MultiValueMap<String, Object> partes = new LinkedMultiValueMap<>();
        partes.add("datos", datosPart);
        partes.add("archivo", archivoEntity);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        if (token != null && !token.isBlank()) {
            headers.setBearerAuth(token);
        }
        return rest.exchange(url("/api/documentos"), HttpMethod.POST,
                new HttpEntity<>(partes, headers), String.class);
    }
}
