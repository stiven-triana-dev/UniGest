package com.unigest.config;

import jakarta.servlet.http.HttpServletRequest;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.HexFormat;
import java.util.regex.Pattern;

final class IpCliente {
    private static final String OCTETO = "(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)";
    private static final Pattern IPV4 = Pattern.compile(OCTETO + "(\\." + OCTETO + "){3}");
    private static final Pattern IPV6 = Pattern.compile("[0-9a-fA-F:.]*:[0-9a-fA-F:.]*");

    private final String encabezado;

    IpCliente(String encabezado, boolean enRender) {
        String propio = encabezado == null ? "" : encabezado.trim();
        this.encabezado = propio.isEmpty() && enRender ? "CF-Connecting-IP" : propio;
    }

    String red(HttpServletRequest request) {
        String informada = encabezado.isEmpty() ? null : red(request.getHeader(encabezado));
        if (informada != null) return informada;
        String directa = red(request.getRemoteAddr());
        return directa == null ? "desconocida" : directa;
    }

    private static String red(String valor) {
        if (valor == null) return null;
        String ip = valor.trim();
        if (IPV4.matcher(ip).matches()) return ip;
        if (ip.length() > 45 || !IPV6.matcher(ip).matches()) return null;
        try {
            InetAddress direccion = InetAddress.getByName(ip);
            return direccion instanceof Inet6Address
                ? HexFormat.of().formatHex(direccion.getAddress(), 0, 8) + "::/64"
                : direccion.getHostAddress();
        } catch (UnknownHostException e) {
            return null;
        }
    }
}
