package com.example.lexcloud.api;

import com.example.lexcloud.dto.request.LoginRequestDTO;
import com.example.lexcloud.dto.request.PerfilUpdateRequestDTO;
import com.example.lexcloud.dto.request.RegisterRequestDTO;
import com.example.lexcloud.dto.response.AuthResponseDTO;
import com.example.lexcloud.dto.response.MeResponseDTO;
import com.example.lexcloud.dto.response.PerfilResponseDTO;
import com.example.lexcloud.exception.DemasiadosIntentosException;
import com.example.lexcloud.security.BloqueoCuentaLoginService;
import com.example.lexcloud.security.jwt.JwtUtil;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.security.service.TokenRevocadoService;
import com.example.lexcloud.security.service.UserDetailsImpl;
import com.example.lexcloud.service.AuditoriaSeguridadService;
import com.example.lexcloud.service.AuthService;
import com.example.lexcloud.service.PerfilService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;
    private final AuthService authService;
    private final ContextoSeguridad contextoSeguridad;
    private final TokenRevocadoService tokenRevocadoService;
    private final BloqueoCuentaLoginService bloqueoCuentaService;
    private final AuditoriaSeguridadService auditoriaService;
    private final PerfilService perfilService;

    public AuthController(AuthenticationManager authenticationManager,
                          JwtUtil jwtUtil,
                          AuthService authService,
                          ContextoSeguridad contextoSeguridad,
                          TokenRevocadoService tokenRevocadoService,
                          BloqueoCuentaLoginService bloqueoCuentaService,
                          AuditoriaSeguridadService auditoriaService,
                          PerfilService perfilService) {
        this.authenticationManager = authenticationManager;
        this.jwtUtil = jwtUtil;
        this.authService = authService;
        this.contextoSeguridad = contextoSeguridad;
        this.tokenRevocadoService = tokenRevocadoService;
        this.bloqueoCuentaService = bloqueoCuentaService;
        this.auditoriaService = auditoriaService;
        this.perfilService = perfilService;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponseDTO> login(
            @Valid @RequestBody LoginRequestDTO loginRequest) {

        // Fusión Fase 1A (B7): bloqueo por CUENTA, independiente del filtro
        // por IP (10/min). 5 fallos en 15 min → el 6º intento responde 429
        // aunque la clave sea correcta. Se comprueba ANTES de autenticar;
        // el correo se normaliza igual que en el registro (trim + minúsculas).
        String correo = BloqueoCuentaLoginService.normalizar(loginRequest.correo());
        if (correo != null && bloqueoCuentaService.estaBloqueada(correo)) {
            // OWASP: el intento contra una cuenta bloqueada queda
            // auditado, best-effort como el login fallido (un fallo de
            // auditoría no debe convertir el 429 en un 500). Sin
            // contraseña, nunca.
            try {
                auditoriaService.registrar(
                        AuditoriaSeguridadService.ACCION_LOGIN_BLOQUEADO,
                        "LOGIN", null, null,
                        "Intento de inicio de sesión con la cuenta bloqueada: "
                                + correo);
            } catch (Exception e) {
                log.warn("No se pudo auditar el login bloqueado: {}",
                        e.getMessage());
            }
            throw new DemasiadosIntentosException(
                    "Demasiados intentos fallidos de inicio de sesión. Intenta de nuevo más tarde.",
                    bloqueoCuentaService.segundosRestantes(correo));
        }

        Authentication authentication;
        try {
            // OWASP: se autentica con el correo NORMALIZADO (trim +
            // minúsculas, igual que en el registro y en el bloqueo por
            // cuenta): antes " Admin@X.com " no encontraba la cuenta
            // registrada como "admin@x.com".
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(
                            correo, loginRequest.password()));
        } catch (AuthenticationException e) {
            // Cualquier fallo de autenticación (clave incorrecta, correo
            // inexistente o cuenta inactiva: el proveedor no los distingue)
            // suma al contador de la cuenta y queda auditado. La excepción
            // se re-lanza tal cual: el 401 genérico no cambia.
            if (correo != null) {
                bloqueoCuentaService.registrarFallo(correo);
            }
            registrarLoginFallido(correo);
            throw e;
        }

        SecurityContextHolder.getContext().setAuthentication(authentication);

        String jwt = jwtUtil.generateJwtToken(authentication);

        // C10 — token SOLO Bearer: ya no se crea ninguna cookie jwt_token.
        // El token viaja únicamente en el cuerpo de la respuesta y el
        // cliente debe enviarlo en el header `Authorization: Bearer <token>`
        // en cada petición. Sin cookie de sesión no hay nada que un sitio
        // malicioso pueda hacer enviar al navegador (ver WebSecurityConfig).

        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();

        // Éxito: la racha de fallos se rompe.
        if (correo != null) {
            bloqueoCuentaService.limpiar(correo);
        }

        // Fusión Fase 1A (A3): el login exitoso queda auditado ANTES de
        // entregar el token (fail-closed: si la auditoría falla, no hay
        // sesión). El actor lo resuelve el servicio desde la sesión que
        // se acaba de fijar; la firma es la del usuario (null para el
        // súper admin, que es global).
        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_LOGIN_EXITOSO,
                "LOGIN", userDetails.getId(),
                contextoSeguridad.idFirmaAutenticada().orElse(null),
                "Inicio de sesión: " + userDetails.getUsername());

        return ResponseEntity.ok(new AuthResponseDTO(
                jwt,
                userDetails.getId(),
                userDetails.getNombreCompleto(),
                userDetails.getUsername(),
                userDetails.getCc(),
                userDetails.getNombreRol(),
                true
        ));
    }

    /**
     * Auditoría best-effort del login fallido: no hay operación que
     * revertir y propagar el fallo convertiría el 401 en un 500. El
     * actor queda NULL (no hay sesión) y el detalle lleva solo el correo
     * intentado, nunca la contraseña. Ver la decisión documentada en
     * {@link AuditoriaSeguridadService}.
     */
    private void registrarLoginFallido(String correoNormalizado) {
        try {
            auditoriaService.registrar(AuditoriaSeguridadService.ACCION_LOGIN_FALLIDO,
                    "LOGIN", null, null,
                    correoNormalizado == null
                            ? "Intento fallido de inicio de sesión"
                            : "Intento fallido de inicio de sesión: " + correoNormalizado);
        } catch (Exception e) {
            log.warn("No se pudo auditar el login fallido: {}", e.getMessage());
        }
    }

    @PostMapping("/register")
    public ResponseEntity<?> registerUser(
            @Valid @RequestBody RegisterRequestDTO registerRequest) {
        authService.registrar(registerRequest);
        // Crea un recurso (credenciales): 201, no 200.
        return ResponseEntity.status(HttpStatus.CREATED).body("Usuario registrado exitosamente");
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest request) {
        // H-03 — el logout ahora REVOCA el token vigente: su `jti` se
        // inserta en tokens_revocados (migración V6) y AuthTokenFilter
        // rechazará cualquier petición que lo presente. Con Bearer-only
        // sigue sin haber sesión de servidor ni cookie que borrar: el
        // cliente descarta el token por su cuenta, y el servidor además
        // lo invalida. La respuesta es 200 cuando la petición llega
        // autenticada (token vigente, revocado o legacy sin `jti`): no
        // filtrar si la revocación tuvo efecto. OJO: un token YA revocado
        // o inválido no llega aquí — AuthTokenFilter lo deja sin
        // autenticar y la cadena responde 401 — así que el segundo
        // logout con el mismo token da 401, no 200.
        String jwt = parseBearerToken(request);
        Integer idPersona = null;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserDetailsImpl principal) {
            idPersona = principal.getId();
        }
        if (jwt != null && jwtUtil.validateJwtToken(jwt)) {
            String jti = jwtUtil.getJtiFromJwtToken(jwt);
            if (jti != null) {
                tokenRevocadoService.revocar(jti, jwtUtil.getExpirationFromJwtToken(jwt), idPersona);
            }
            // Token legacy sin `jti`: no revocable; expira solo (máximo
            // 24 h). TokenRevocadoService lo registra en el log.
        }
        // Fusión Fase 1A (A3): el cierre de sesión queda auditado.
        // Best-effort: la revocación ya ocurrió y el 200 dice la verdad
        // (la sesión está cerrada); un fallo de auditoría no debe
        // convertirlo en un 500 que mienta sobre lo sucedido. El actor es
        // el usuario autenticado de la petición.
        try {
            auditoriaService.registrar(AuditoriaSeguridadService.ACCION_LOGOUT,
                    "LOGIN", idPersona,
                    contextoSeguridad.idFirmaAutenticada().orElse(null),
                    "Cierre de sesión");
        } catch (Exception e) {
            log.warn("No se pudo auditar el cierre de sesión: {}", e.getMessage());
        }
        return ResponseEntity.ok("Sesión cerrada correctamente");
    }

    /**
     * Token Bearer del header {@code Authorization} (mismo criterio que
     * AuthTokenFilter.parseJwt): solo Bearer, nunca cookie.
     */
    private String parseBearerToken(HttpServletRequest request) {
        String headerAuth = request.getHeader("Authorization");
        if (headerAuth != null && headerAuth.startsWith("Bearer ")) {
            return headerAuth.substring(7);
        }
        return null;
    }

    // Fusión Fase 1A (B7): SOLO admin (el servicio además lo exige: doble
    // capa, mismo criterio). Sin autenticación la cadena responde 401
    // antes de llegar aquí; un no-admin recibe 403 sin oráculo.
    @PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('ADMINISTRADOR')")
    @GetMapping("/existe-correo/{correo}")
    public ResponseEntity<Boolean> existeCorreo(@PathVariable String correo) {
        return ResponseEntity.ok(authService.existeCorreo(correo.trim()));
    }

    @GetMapping("/me")
    @Transactional(readOnly = true)
    public ResponseEntity<MeResponseDTO> me(Authentication authentication) {
        // Defensa: la ruta exige autenticación (WebSecurityConfig), pero si
        // alguna vez llega sin principal válido, 401 — nunca un NPE (500).
        if (authentication == null || !(authentication.getPrincipal() instanceof UserDetailsImpl userDetails)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        // El endpoint exige autenticación (ver WebSecurityConfig), así que
        // el principal es siempre el UserDetailsImpl del token Bearer.
        // El front lo usa como guarda de ruta del dashboard y para mostrar
        // nombre/rol (ver src/lib/session.ts): sin /me válido el dashboard
        // no se renderiza.
        // (userDetails ya extraído en la guarda de arriba.)

        // idFirma: la firma del abogado vinculado a esta persona, solo si
        // el vínculo está activo (A5/N3: el filtro de activo vive en
        // ContextoSeguridad.idFirmaAutenticada). Un admin sin registro de
        // abogado (p. ej. el primer usuario) no tiene firma: null, y el
        // front lo tolera (normalizeMe lo convierte en null).
        Integer idFirma = contextoSeguridad.idFirmaAutenticada().orElse(null);

        return ResponseEntity.ok(new MeResponseDTO(
                userDetails.getId(),
                userDetails.getNombreCompleto(),
                userDetails.getUsername(),
                userDetails.getCc(),
                userDetails.getNombreRol(),
                true,
                idFirma
        ));
    }

    /**
     * Perfil propio para la pantalla «Mi perfil»: nombre y apellido por
     * separado, teléfono, y correo/rol/firma de solo lectura. /me no
     * basta para poblar el formulario (nombre ya unido, sin teléfono ni
     * nombre de firma). Cualquier rol autenticado, solo su persona: el
     * id sale del token (ver PerfilService).
     */
    @GetMapping("/me/perfil")
    public ResponseEntity<PerfilResponseDTO> miPerfil() {
        return ResponseEntity.ok(perfilService.obtenerPerfil());
    }

    /**
     * Autoedición del perfil propio con lista blanca estricta: nombre,
     * apellido y teléfono. La contraseña NO se puede cambiar por aquí
     * (decisión de producto: demo pública con cuentas de prueba), y
     * correo, rol, firma, activo y cc tampoco: el DTO no tiene esos
     * campos y cualquier extra en el JSON se ignora. Queda auditado.
     */
    @PutMapping("/me/perfil")
    public ResponseEntity<PerfilResponseDTO> actualizarMiPerfil(
            @Valid @RequestBody PerfilUpdateRequestDTO request) {
        return ResponseEntity.ok(perfilService.actualizarPerfil(request));
    }
}
