package com.example.lexcloud.security.service;

import com.example.lexcloud.entidades.Login;
import com.example.lexcloud.entidades.Persona;
import com.fasterxml.jackson.annotation.JsonIgnore;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class UserDetailsImpl implements UserDetails {
    private Integer id;
    private String email;
    private String nombreCompleto;
    private String cc;
    private String nombreRol;

    @JsonIgnore
    private String password;

    private Collection<? extends GrantedAuthority> authorities;

    // Constructor completo
    public UserDetailsImpl(Integer id, String email, String password,
                           String nombreCompleto, String cc, String nombreRol,
                           Collection<? extends GrantedAuthority> authorities) {
        this.id = id;
        this.email = email;
        this.password = password;
        this.nombreCompleto = nombreCompleto;
        this.cc = cc;
        this.nombreRol = nombreRol;
        this.authorities = authorities;
    }

    public static UserDetailsImpl build(Persona persona, Login login) {
        // Suponiendo que el rol viene de la persona o el login (ej: persona.getRol().getNombre())
        String rol = (persona.getRol() != null) ? persona.getRol().getNombre() : "Cliente";

        // Fusión Fase 1A (B3): la autoridad lleva el prefijo `ROLE_` y el
        // nombre normalizado (mayúsculas, sin espacios extremos), para que
        // `hasRole('SUPER_ADMIN')` / `hasRole('ADMINISTRADOR')` funcionen en
        // los `@PreAuthorize` de los controladores. Sin el prefijo, hasRole()
        // nunca coincidía (ese era el hueco de B3: la autoridad era el
        // nombre crudo, p. ej. "ABOGADO").
        //
        // El nombre que se muestra (`nombreRol`, JWT, /me) sigue siendo el
        // crudo de la BD; solo la autoridad se normaliza. Las autoridades se
        // reconstruyen en CADA petición (AuthTokenFilter →
        // UserDetailsServiceImpl → build), así que un cambio de rol en BD
        // tiene efecto sin esperar a que el token expire.
        //
        // Límite conocido: hasRole() compara por NOMBRE de rol, mientras
        // las guardas de servicio comparan el flag `roles.es_admin`. Para
        // los roles de la semilla (SUPER_ADMIN, ADMINISTRADOR, ABOGADO,
        // SECRETARIA) ambas vías coinciden. Un rol personalizado con
        // es_admin=true pero otro nombre pasaría la guarda de servicio y
        // sería denegado por el @PreAuthorize (fail-closed); y un rol
        // llamado ADMINISTRADOR con es_admin=false pasaría el @PreAuthorize
        // y sería denegado por el servicio (también fail-closed). Ver el
        // mapa de fusión (`fusion-fase1-mapa.md`, B3).
        List<GrantedAuthority> authorities = Collections.singletonList(
                new SimpleGrantedAuthority("ROLE_" + rol.trim().toUpperCase(Locale.ROOT))
        );

        return new UserDetailsImpl(
                persona.getId(),
                login.getCorreo(),
                login.getPassword(),
                persona.getNombre() + " " + persona.getApellido(), // Concatenamos nombre completo
                persona.getCc(),
                rol,
                authorities
        );
    }

    // Getters para tus DTOs
    public Integer getId() { return id; }
    public String getNombreCompleto() { return nombreCompleto; }
    public String getCc() { return cc; }
    public String getNombreRol() { return nombreRol; }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() { return password; }

    @Override
    public String getUsername() { return email; }

    @Override
    public boolean isAccountNonExpired() { return true; }

    @Override
    public boolean isAccountNonLocked() { return true; }

    @Override
    public boolean isCredentialsNonExpired() { return true; }

    @Override
    public boolean isEnabled() { return true; }
}