package com.unigest.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.*;

class IpClienteTest {
    private static MockHttpServletRequest peticion(String directa, String cloudflare) {
        var peticion = new MockHttpServletRequest();
        peticion.setRemoteAddr(directa);
        if (cloudflare != null) peticion.addHeader("CF-Connecting-IP", cloudflare);
        return peticion;
    }

    @Test
    void enRenderUsaLaIpQueInformaCloudflare() {
        assertEquals("203.0.113.9", new IpCliente("", true).red(peticion("10.0.0.1", "203.0.113.9")));
    }

    @Test
    void fueraDeRenderIgnoraElEncabezadoPorqueSePuedeInventar() {
        assertEquals("10.0.0.1", new IpCliente("", false).red(peticion("10.0.0.1", "203.0.113.9")));
        assertEquals("10.0.0.1", new IpCliente(null, false).red(peticion("10.0.0.1", "203.0.113.9")));
    }

    @Test
    void permiteOtroEncabezado() {
        var peticion = peticion("10.0.0.1", "203.0.113.9");
        peticion.addHeader("X-Real-IP", "198.51.100.4");
        assertEquals("198.51.100.4", new IpCliente(" X-Real-IP ", true).red(peticion));
    }

    @ParameterizedTest
    @CsvSource({
        "2001:db8:1:2::1, 2001:db8:1:2:ffff::9, true",
        "2001:db8:1:2::1, 2001:db8:1:3::1, false",
        "::ffff:203.0.113.9, 203.0.113.9, true"
    })
    void agrupaLasDireccionesDeUnaMismaRed(String una, String otra, boolean iguales) {
        var ip = new IpCliente("", true);
        assertEquals(iguales, ip.red(peticion("10.0.0.1", una)).equals(ip.red(peticion("10.0.0.1", otra))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "ejemplo.com", "999.1.1.1", "1.2.3.4, 5.6.7.8", "::::", "12345::1"})
    void siElEncabezadoNoEsUnaIpUsaLaDirecta(String valor) {
        assertEquals("10.0.0.1", new IpCliente("", true).red(peticion("10.0.0.1", valor)));
    }

    @Test
    void sinNingunaIpAgrupaComoDesconocida() {
        assertEquals("desconocida", new IpCliente("", false).red(peticion("", null)));
    }
}
