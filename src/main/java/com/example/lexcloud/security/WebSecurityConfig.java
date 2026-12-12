package com.example.lexcloud.security;

import com.example.lexcloud.security.jwt.exception.AuthEntryPointJwt;
import com.example.lexcloud.security.jwt.AuthTokenFilter;
import com.example.lexcloud.security.jwt.JwtUtil;
import com.example.lexcloud.security.service.TokenRevocadoService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableMethodSecurity
public class WebSecurityConfig {

    private final AuthEntryPointJwt unauthorizedHandler;
    private final JwtUtil jwtUtil;

    // Orígenes CORS permitidos, separados por coma y sin trailing slash.
    // Configurable con la variable LEXCLOUD_CORS_ORIGINS para agregar
    // dominios (p. ej. lexcloud.akmonstudios.com) sin tocar código.
    @Value("${lexcloud.cors.origins:http://localhost:3000,https://lex-cloud.vercel.app,https://lexcloud.akmonstudios.com}")
    private String corsOrigins;

    public WebSecurityConfig(AuthEntryPointJwt unauthorizedHandler, JwtUtil jwtUtil) {
        this.unauthorizedHandler = unauthorizedHandler;
        this.jwtUtil = jwtUtil;
    }

    @Bean
    public AuthTokenFilter authenticationJwtTokenFilter(UserDetailsService userDetailsService,
                                                       TokenRevocadoService tokenRevocadoService) {
        return new AuthTokenFilter(jwtUtil, userDetailsService, tokenRevocadoService);
    }

    // S3 — límite de intentos en el login (10/minuto por IP → 429).
    // Filtro propio, registrado antes del filtro JWT en la cadena.
    @Bean
    public RateLimitLoginFilter rateLimitLoginFilter() {
        return new RateLimitLoginFilter();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider(UserDetailsService userDetailsService) {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder());
        return authProvider;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authConfig) throws Exception {
        return authConfig.getAuthenticationManager();
    }

    // Definimos el Bean de CORS de forma externa para mayor claridad
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();

        // IMPORTANTE: No usar trailing slashes en los dominios
        config.setAllowedOrigins(Arrays.stream(corsOrigins.split(","))
                .map(String::trim)
                .filter(origen -> !origen.isEmpty())
                .toList());

        // S5 — PATCH: los 8 endpoints PATCH (reactivar, autorizar,
        // desautorizar, rechazar, desactivar) fallaban el preflight del
        // navegador porque no estaba en los métodos permitidos.
        config.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        // OWASP: Bearer-only, sin cookies: no hay credenciales que el
        // navegador deba enviar en CORS. allowCredentials=true solo
        // ampliaba la superficie (y con orígenes concretos no hacía
        // falta para el Authorization header, que es header permitido).
        config.setAllowCredentials(false);

        // Permitimos todos los headers necesarios para JWT
        config.setAllowedHeaders(Arrays.asList("Authorization", "Cache-Control", "Content-Type", "Accept"));

        // Exponemos el header Authorization por si decides enviarlo por ahí.
        // S5: se quitó "Set-Cookie": con Bearer-only (C10) el servidor ya no
        // crea ninguna cookie, era un residuo.
        config.setExposedHeaders(List.of("Authorization"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
                                           AuthTokenFilter authTokenFilter,
                                           RateLimitLoginFilter rateLimitLoginFilter,
                                           DaoAuthenticationProvider authProvider) throws Exception {
        http
                // CSRF desactivado porque con Bearer-only no hay cookie de
                // sesión: un sitio malicioso no puede hacer que el navegador
                // envíe el token (vive en el cliente, no en una cookie), así
                // que no hay petición forjada que aprovechar. Si algún día
                // vuelve una cookie de autenticación, el CSRF debe reactivarse.
                .csrf(AbstractHttpConfigurer::disable)
                // OWASP: headers de seguridad. La API solo devuelve JSON
                // (y archivos con Content-Disposition): nada debe
                // cargarse ni enmarcarse desde estas respuestas.
                // - CSP default-src 'none' + frame-ancestors 'none':
                //   si una respuesta se abriera como documento, no carga
                //   recursos ni puede enmarcarse (clickjacking).
                // - Referrer-Policy no-referrer: las URLs con token de
                //   descarga no se filtran como Referer.
                // - Permissions-Policy restrictiva: sin cámara, micro,
                //   geolocalización ni pagos desde este origen.
                // - HSTS 1 año con subdominios (solo se emite en HTTPS,
                //   que es como Render sirve el servicio tras su proxy).
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives(
                                "default-src 'none'; frame-ancestors 'none'"))
                        .referrerPolicy(referrer -> referrer.policy(
                                ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                        .permissionsPolicyHeader(permissions -> permissions.policy(
                                "camera=(), microphone=(), geolocation=(), "
                                        + "payment=(), usb=(), interest-cohort=()"))
                        .httpStrictTransportSecurity(hsts -> hsts
                                .includeSubDomains(true)
                                .maxAgeInSeconds(31_536_000L)))
                // Usamos el bean corsConfigurationSource definido arriba
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .exceptionHandling(exception -> exception.authenticationEntryPoint(unauthorizedHandler))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth ->
                        // B5 — permitAll para /api/auth/login y /api/auth/register.
                        // El resto de /api/auth/** (logout, existe-correo) exige
                        // autenticación: /api/test/** ya no es público (no existe
                        // ningún controlador bajo /api/test; era una puerta latente).
                        // /register es público a nivel de filtro PORQUE el candado
                        // real vive en AuthServiceImpl.registrar (C1): solo permite
                        // registrar sin admin cuando todavía no existe NINGUNA
                        // credencial (bootstrap de la primera cuenta); en cuanto
                        // existe una, exige sesión de admin y el llamador sin
                        // sesión recibe 403. Si /register exigiera autenticación
                        // aquí, el bootstrap sería imposible: no habría cuenta
                        // con la que autenticarse.
                        // OWASP: permitAll SOLO en POST (login/register no
                        // existen en otro método; un GET público a esas
                        // rutas era superficie innecesaria).
                        auth.requestMatchers(HttpMethod.POST,
                                        "/api/auth/login", "/api/auth/register").permitAll()
                                // Fase 2A-2 — la descarga por enlace firmado se
                                // autentica con el token de un solo uso (query
                                // param), no con Bearer: el endpoint valida el
                                // token, lo consume y audita la descarga; sin
                                // token válido es 404. Solo esta ruta EXACTA es
                                // pública: /api/documentos/descargar/{id} sigue
                                // exigiendo Bearer (el AuthTokenFilter no
                                // bloquea: sin Bearer la petición sigue sin
                                // autenticar y la decide esta regla).
                                .requestMatchers(HttpMethod.GET, "/api/documentos/descargar").permitAll()
                                // V15 — la descarga del documento temporal
                                // de cliente (sin caso) se autentica con
                                // su token reutilizable de 7 días (query
                                // param), no con Bearer: el endpoint
                                // valida el token y audita la descarga;
                                // token vencido, eliminado o inexistente
                                // es el mismo 404 neutro. Solo esta ruta
                                // EXACTA es pública: el resto de
                                // /api/clientes/** sigue exigiendo Bearer
                                // (y el @PreAuthorize de personal de
                                // firma en sus endpoints).
                                .requestMatchers(HttpMethod.GET, "/api/clientes/documentos/descargar").permitAll()
                                // Fase 3 — /health es público a propósito:
                                // Render lo usa como healthCheckPath y
                                // UptimeRobot como keep-alive (su plan
                                // gratuito chequea con HEAD, por eso se
                                // permiten GET y HEAD). Solo verifica
                                // conectividad con la BD y responde UP/DOWN
                                // sin exponer detalles internos.
                                .requestMatchers(HttpMethod.GET, "/health").permitAll()
                                .requestMatchers(HttpMethod.HEAD, "/health").permitAll()
                                .anyRequest().authenticated()
                );

        http.authenticationProvider(authProvider);
        // S3: el límite de login corre antes que el filtro JWT (el login no
        // lleva token) y solo actúa sobre POST /api/auth/login.
        http.addFilterBefore(rateLimitLoginFilter, UsernamePasswordAuthenticationFilter.class);
        http.addFilterBefore(authTokenFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}