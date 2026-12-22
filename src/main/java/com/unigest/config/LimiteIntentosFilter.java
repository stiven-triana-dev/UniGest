package com.unigest.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

class LimiteIntentosFilter extends OncePerRequestFilter {
    static final String LOGIN = "/api/v1/auth/login";
    static final String CAMBIAR_CLAVE = "/api/v1/auth/cambiar-clave";

    private final IpCliente ipCliente;
    private final LimiteIntentos porCuenta;
    private final LimiteIntentos porRed;

    LimiteIntentosFilter(IpCliente ipCliente) {
        this.ipCliente = ipCliente;
        this.porCuenta = new LimiteIntentos(10, Duration.ofMinutes(15), Clock.systemUTC());
        this.porRed = new LimiteIntentos(50, Duration.ofMinutes(15), Clock.systemUTC());
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String ruta = request.getRequestURI();
        return !"POST".equals(request.getMethod()) || !(LOGIN.equals(ruta) || CAMBIAR_CLAVE.equals(ruta));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain cadena) throws ServletException, IOException {
        if (LOGIN.equals(request.getRequestURI())) limitarLogin(request, response, cadena);
        else limitarCambio(request, response, cadena);
    }

    private void limitarLogin(HttpServletRequest request, HttpServletResponse response,
            FilterChain cadena) throws ServletException, IOException {
        String red = ipCliente.red(request);
        String correo = request.getParameter("username") == null ? ""
            : request.getParameter("username").trim().toLowerCase(Locale.ROOT);
        String cuenta = red + "|" + correo.substring(0, Math.min(correo.length(), 180));
        if (!porRed.tomar(red)) {
            rechazar(response, porRed.segundosRestantes(red));
            return;
        }
        if (!porCuenta.tomar(cuenta)) {
            porRed.devolver(red);
            rechazar(response, porCuenta.segundosRestantes(cuenta));
            return;
        }
        cadena.doFilter(request, response);
        if (response.getStatus() != HttpStatus.UNAUTHORIZED.value()) {
            porRed.devolver(red);
            porCuenta.devolver(cuenta);
        }
    }

    private void limitarCambio(HttpServletRequest request, HttpServletResponse response,
            FilterChain cadena) throws ServletException, IOException {
        var autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion == null) {
            cadena.doFilter(request, response);
            return;
        }
        String cuenta = "cambio|" + autenticacion.getName().toLowerCase(Locale.ROOT);
        if (!porCuenta.tomar(cuenta)) {
            rechazar(response, porCuenta.segundosRestantes(cuenta));
            return;
        }
        cadena.doFilter(request, response);
        if (response.getStatus() != HttpStatus.BAD_REQUEST.value()) porCuenta.devolver(cuenta);
    }

    private static void rechazar(HttpServletResponse response, long segundos) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader("Retry-After", Long.toString(segundos));
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"error\":\"Demasiados intentos. Espera unos minutos y vuelve a intentar.\"}");
    }
}
