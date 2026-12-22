package com.unigest.usuario;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class SesionVigenteFilter extends OncePerRequestFilter {
    private final UsuarioRepository usuarios;

    public SesionVigenteFilter(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain cadena) throws ServletException, IOException {
        var autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion != null && autenticacion.getPrincipal() instanceof CuentaSesion cuenta
                && usuarios.findByCorreoIgnoreCase(cuenta.getUsername()).filter(cuenta::sigueVigente).isEmpty()) {
            SecurityContextHolder.clearContext();
            var sesion = request.getSession(false);
            if (sesion != null) sesion.invalidate();
        }
        cadena.doFilter(request, response);
    }
}
