package com.unigest.usuario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

class AdministradorInicializadorTest {

    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final RolRepository roles = mock(RolRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);

    private AdministradorInicializador inicializador(String correo, String clave) {
        AdministradorInicializador inicializador = new AdministradorInicializador(usuarios, roles, encoder);
        ReflectionTestUtils.setField(inicializador, "correo", correo);
        ReflectionTestUtils.setField(inicializador, "clave", clave);
        return inicializador;
    }

    private static Rol rol(String codigo) {
        Rol rol = mock(Rol.class);
        when(rol.getCodigo()).thenReturn(codigo);
        return rol;
    }

    @Test
    void sinCorreoNiClaveNoHaceNada() {
        inicializador("", "").run(null);
        verifyNoInteractions(usuarios, roles, encoder);
    }

    @ParameterizedTest
    @CsvSource(value = {"admin@unigest.co|''", "''|clave-de-doce-caracteres", "admin@unigest.co|corta-11ch"}, delimiter = '|')
    void exigeCorreoYUnaClaveDeDoceOMas(String correo, String clave) {
        var error = assertThrows(IllegalStateException.class, () -> inicializador(correo, clave).run(null));
        assertEquals("Configura un correo y una contraseña de 12 o más caracteres", error.getMessage());
        verify(usuarios, never()).save(any());
    }

    @Test
    void siElAdministradorYaExisteNoLoToca() {
        Usuario existente = mock(Usuario.class);
        Rol admin = rol("ADMIN");
        when(existente.obtenerRoles()).thenReturn(Set.of(admin));
        when(usuarios.findByCorreoIgnoreCase("admin@unigest.co")).thenReturn(Optional.of(existente));

        inicializador(" Admin@UniGest.co ", "clave-de-doce-caracteres").run(null);

        verify(usuarios, never()).save(any());
        verifyNoInteractions(encoder);
    }

    @Test
    void noConvierteEnAdministradorAOtraCuenta() {
        Usuario existente = mock(Usuario.class);
        Rol docente = rol("DOCENTE");
        when(existente.obtenerRoles()).thenReturn(Set.of(docente));
        when(usuarios.findByCorreoIgnoreCase("docente@unigest.co")).thenReturn(Optional.of(existente));

        var error = assertThrows(IllegalStateException.class,
                () -> inicializador("docente@unigest.co", "clave-de-doce-caracteres").run(null));

        assertEquals("El correo ya pertenece a otra cuenta", error.getMessage());
        verify(usuarios, never()).save(any());
    }

    @Test
    void sinElRolAdminNoArranca() {
        when(usuarios.findByCorreoIgnoreCase("admin@unigest.co")).thenReturn(Optional.empty());
        when(roles.findByCodigo("ADMIN")).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class, () -> inicializador("admin@unigest.co", "clave-de-doce-caracteres").run(null));
        verify(usuarios, never()).save(any());
    }

    @Test
    void creaElAdministradorConElCorreoNormalizadoYLaClaveCifrada() {
        Rol admin = rol("ADMIN");
        when(usuarios.findByCorreoIgnoreCase("admin@unigest.co")).thenReturn(Optional.empty());
        when(roles.findByCodigo("ADMIN")).thenReturn(Optional.of(admin));
        when(encoder.encode("clave-de-doce-caracteres")).thenReturn("{bcrypt}cifrada");

        inicializador("  ADMIN@UniGest.co ", "clave-de-doce-caracteres").run(null);

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(guardado.capture());
        assertEquals("admin@unigest.co", guardado.getValue().getCorreo());
        assertEquals("{bcrypt}cifrada", ReflectionTestUtils.getField(guardado.getValue(), "claveHash"));
    }
}
