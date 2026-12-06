package com.unigest.docente;

import com.unigest.usuario.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocenteServiceTest {

    @Mock
    private DocenteRepository docentes;

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private RolRepository roles;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private Rol rol;

    @InjectMocks
    private DocenteService servicio;

    private DocenteRequest solicitud() {
        return new DocenteRequest(
                "Ana",
                "Pérez",
                "ANA@UNIGEST.LOCAL",
                "DOC-01",
                "CED-001",
                LocalDate.of(2025, 1, 15)
        );
    }

    private Docente docente() {
        Usuario usuario = new Usuario(
                "Ana", "Pérez", "ana@unigest.local",
                "hash", rol
        );

        return new Docente(
                usuario, "DOC-01", "CED-001",
                LocalDate.of(2025, 1, 15)
        );
    }

    @Test
    void registraDocenteCorrectamente() {
        when(roles.findByCodigo("DOCENTE"))
                .thenReturn(Optional.of(rol));

        when(passwordEncoder.encode(anyString()))
                .thenReturn("hash");

        when(usuarios.save(any(Usuario.class)))
                .thenAnswer(i -> i.getArgument(0));

        when(docentes.save(any(Docente.class)))
                .thenAnswer(i -> i.getArgument(0));

        DocenteResponse resultado = servicio.crear(solicitud());

        assertEquals("ana@unigest.local", resultado.correo());
        assertEquals("DOC-01", resultado.codigo());
        assertEquals("CED-001", resultado.documento());

        verify(usuarios).save(any(Usuario.class));
        verify(docentes).save(any(Docente.class));
    }

    @Test
    void rechazaCorreoDuplicado() {
        when(usuarios.existsByCorreoIgnoreCase("ana@unigest.local"))
                .thenReturn(true);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> servicio.crear(solicitud())
        );

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());

        verify(usuarios, never()).save(any(Usuario.class));
        verify(docentes, never()).save(any(Docente.class));
    }

    @Test
    void consultaDocenteExistente() {
        when(docentes.findById(1L))
                .thenReturn(Optional.of(docente()));

        DocenteResponse resultado = servicio.consultar(1L);

        assertEquals("DOC-01", resultado.codigo());
        assertEquals("Ana", resultado.nombres());
    }

    @Test
    void actualizaDatosSinCambiarFecha() {
        Docente actual = docente();

        when(docentes.findById(1L))
                .thenReturn(Optional.of(actual));

        DocenteRequest cambios = new DocenteRequest(
                "Laura",
                "Gómez",
                "laura@unigest.local",
                "DOC-02",
                "CED-002",
                LocalDate.of(2026, 1, 1)
        );

        DocenteResponse resultado = servicio.actualizar(1L, cambios);

        assertEquals("Laura", resultado.nombres());
        assertEquals("DOC-02", resultado.codigo());
        assertEquals("CED-002", resultado.documento());

        assertEquals(
                LocalDate.of(2025, 1, 15),
                resultado.fechaVinculacion()
        );
    }

    @Test
    void desactivaDocenteSinEliminarlo() {
        Docente actual = docente();

        when(docentes.findById(1L))
                .thenReturn(Optional.of(actual));

        servicio.desactivar(1L);

        assertFalse(actual.getUsuario().isActivo());

        verify(docentes, never())
                .delete(any(Docente.class));
    }

    @Test
    void buscarNormalizaTextoYAplicaPaginacion() {
        when(docentes.buscarActivos(eq("ana"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(docente())));

        var resultado = servicio.listar("  ANA ", 2, 15);

        assertEquals(1, resultado.getContent().size());
        assertEquals("DOC-01", resultado.getContent().get(0).codigo());

        verify(docentes).buscarActivos(eq("ana"), eq(PageRequest.of(2, 15, Sort.by("id").ascending())));
    }

    @Test
    void busquedaNulaSeTrataComoVacia() {
        when(docentes.buscarActivos(eq(""), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        assertTrue(servicio.listar(null, 0, 10).isEmpty());
    }
}
