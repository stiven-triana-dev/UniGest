package com.unigest.grupo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.unigest.asignatura.Asignatura;
import com.unigest.asignatura.AsignaturaRepository;
import com.unigest.docente.Docente;
import com.unigest.docente.DocenteRepository;
import com.unigest.periodo.Periodo;
import com.unigest.periodo.PeriodoRepository;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GrupoServiceReglasTest {

    @Mock GrupoRepository grupos;
    @Mock AsignaturaRepository asignaturas;
    @Mock DocenteRepository docentes;
    @Mock PeriodoRepository periodos;
    @InjectMocks GrupoService servicio;

    private static GrupoRequest solicitud(String codigo, Integer cupo) {
        return new GrupoRequest(1L, 7L, 1L, codigo, cupo);
    }

    private static HttpStatus estado(ResponseStatusException e) {
        return HttpStatus.valueOf(e.getStatusCode().value());
    }

    private Asignatura asignatura(boolean activa) {
        Asignatura a = mock(Asignatura.class);
        when(a.getId()).thenReturn(1L);
        when(a.isActiva()).thenReturn(activa);
        when(asignaturas.findById(1L)).thenReturn(Optional.of(a));
        return a;
    }

    private Docente docente(boolean activo) {
        Docente d = mock(Docente.class, RETURNS_DEEP_STUBS);
        when(d.getId()).thenReturn(7L);
        when(d.getUsuario().isActivo()).thenReturn(activo);
        when(docentes.findById(7L)).thenReturn(Optional.of(d));
        return d;
    }

    private Periodo periodo(String estadoPeriodo) {
        Periodo p = mock(Periodo.class);
        when(p.getId()).thenReturn(1L);
        when(p.getEstado()).thenReturn(estadoPeriodo);
        when(periodos.findById(1L)).thenReturn(Optional.of(p));
        return p;
    }

    private Grupo grupo(String estadoGrupo, boolean docenteActivo) {
        Grupo g = mock(Grupo.class, RETURNS_DEEP_STUBS);
        when(g.getId()).thenReturn(3L);
        when(g.getEstado()).thenReturn(estadoGrupo);
        when(g.getAsignatura().getId()).thenReturn(1L);
        when(g.getPeriodo().getId()).thenReturn(1L);
        when(g.getDocente().getUsuario().isActivo()).thenReturn(docenteActivo);
        when(grupos.findById(3L)).thenReturn(Optional.of(g));
        return g;
    }

    @Test
    void faltanDatosObligatorios() {
        assertEquals(HttpStatus.BAD_REQUEST, estado(assertThrows(ResponseStatusException.class, () -> servicio.crear(null))));
        for (GrupoRequest incompleta : new GrupoRequest[] {
                new GrupoRequest(null, 7L, 1L, "G1", 30),
                new GrupoRequest(1L, null, 1L, "G1", 30),
                new GrupoRequest(1L, 7L, null, "G1", 30),
                new GrupoRequest(1L, 7L, 1L, "G1", null)}) {
            var error = assertThrows(ResponseStatusException.class, () -> servicio.crear(incompleta));
            assertEquals(HttpStatus.BAD_REQUEST, estado(error));
        }
        verify(grupos, never()).save(any());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -5, 1001})
    void elCupoVaDeUnoAMil(int cupo) {
        var error = assertThrows(ResponseStatusException.class, () -> servicio.crear(solicitud("G1", cupo)));
        assertEquals("El cupo debe estar entre 1 y 1000", error.getReason());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "UN-CODIGO-DE-MAS-DE-QUINCE"})
    void elCodigoEsObligatorioYCorto(String codigo) {
        var error = assertThrows(ResponseStatusException.class, () -> servicio.crear(solicitud(codigo, 30)));
        assertEquals(HttpStatus.BAD_REQUEST, estado(error));
    }

    @Test
    void elCodigoSeGuardaLimpioYEnMayusculas() {
        asignatura(true);
        docente(true);
        periodo("ABIERTO");
        when(grupos.save(any())).thenAnswer(invocacion -> invocacion.getArgument(0));

        GrupoResponse creado = servicio.crear(solicitud("  prog101   g01 ", 1000));

        assertEquals("PROG101 G01", creado.codigo());
        assertEquals(1000, creado.cupo());
        verify(grupos).existsByPeriodoIdAndAsignaturaIdAndCodigo(1L, 1L, "PROG101 G01");
    }

    @Test
    void asignaturaQueNoExisteOInactiva() {
        when(asignaturas.findById(1L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, estado(assertThrows(ResponseStatusException.class, () -> servicio.crear(solicitud("G1", 30)))));

        asignatura(false);
        var inactiva = assertThrows(ResponseStatusException.class, () -> servicio.crear(solicitud("G1", 30)));
        assertEquals(HttpStatus.CONFLICT, estado(inactiva));
        assertEquals("La asignatura está inactiva", inactiva.getReason());
    }

    @Test
    void docenteQueNoExiste() {
        asignatura(true);
        when(docentes.findById(7L)).thenReturn(Optional.empty());
        var error = assertThrows(ResponseStatusException.class, () -> servicio.crear(solicitud("G1", 30)));
        assertEquals(HttpStatus.NOT_FOUND, estado(error));
    }

    @Test
    void periodoQueNoExisteOCerrado() {
        asignatura(true);
        docente(true);
        when(periodos.findById(1L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, estado(assertThrows(ResponseStatusException.class, () -> servicio.crear(solicitud("G1", 30)))));

        periodo("CERRADO");
        var cerrado = assertThrows(ResponseStatusException.class, () -> servicio.crear(solicitud("G1", 30)));
        assertEquals("El período académico está cerrado", cerrado.getReason());
        verify(grupos, never()).save(any());
    }

    @Test
    void consultarUnGrupoQueNoExiste() {
        when(grupos.findById(99L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, estado(assertThrows(ResponseStatusException.class, () -> servicio.consultar(99L))));
    }

    @Test
    void unGrupoCerradoNoSeModifica() {
        grupo("CERRADO", true);
        var error = assertThrows(ResponseStatusException.class, () -> servicio.actualizar(3L, solicitud("G1", 30)));
        assertEquals(HttpStatus.CONFLICT, estado(error));
    }

    @Test
    void noSeCambiaLaAsignaturaNiElPeriodo() {
        grupo("ABIERTO", true);
        var otraAsignatura = assertThrows(ResponseStatusException.class,
                () -> servicio.actualizar(3L, new GrupoRequest(2L, 7L, 1L, "G1", 30)));
        var otroPeriodo = assertThrows(ResponseStatusException.class,
                () -> servicio.actualizar(3L, new GrupoRequest(1L, 7L, 2L, "G1", 30)));
        assertEquals(HttpStatus.BAD_REQUEST, estado(otraAsignatura));
        assertEquals(HttpStatus.BAD_REQUEST, estado(otroPeriodo));
    }

    @Test
    void actualizarConUnCodigoDeOtroGrupoSeRechaza() {
        Grupo g = grupo("ABIERTO", true);
        docente(true);
        when(grupos.existsByPeriodoIdAndAsignaturaIdAndCodigoAndIdNot(1L, 1L, "G2", 3L)).thenReturn(true);

        var error = assertThrows(ResponseStatusException.class, () -> servicio.actualizar(3L, solicitud("g2", 30)));

        assertEquals(HttpStatus.CONFLICT, estado(error));
        verify(g, never()).actualizarDatos(any(), anyString(), any());
    }

    @Test
    void actualizarCambiaDocenteCodigoYCupo() {
        Grupo g = grupo("BORRADOR", true);
        Docente d = docente(true);

        servicio.actualizar(3L, solicitud(" g3 ", 40));

        verify(g).actualizarDatos(d, "G3", 40);
    }

    @Test
    void unEstadoInventadoSeRechaza() {
        grupo("BORRADOR", true);
        var error = assertThrows(ResponseStatusException.class, () -> servicio.cambiarEstado(3L, "pausado"));
        assertEquals(HttpStatus.BAD_REQUEST, estado(error));
    }

    @Test
    void unGrupoCerradoPuedeQuedarseCerrado() {
        Grupo g = grupo("CERRADO", true);
        servicio.cambiarEstado(3L, "cerrado");
        verify(g).cambiarEstado("CERRADO");
    }

    @Test
    void noSeAbreUnGrupoConDocenteInactivoPeroSiSeDejaEnBorrador() {
        Grupo g = grupo("BORRADOR", false);
        var error = assertThrows(ResponseStatusException.class, () -> servicio.cambiarEstado(3L, "ABIERTO"));
        assertEquals("No se puede abrir un grupo con un docente inactivo", error.getReason());

        servicio.cambiarEstado(3L, "borrador");
        verify(g).cambiarEstado("BORRADOR");
    }

    @Test
    void elControladorExigeElEstado() {
        GrupoService mockServicio = mock(GrupoService.class);
        GrupoController controlador = new GrupoController(mockServicio);

        for (Map<String, String> cuerpo : java.util.List.of(Map.<String, String>of(), Map.of("estado", "  "))) {
            var error = assertThrows(ResponseStatusException.class, () -> controlador.cambiarEstado(3L, cuerpo));
            assertEquals(HttpStatus.BAD_REQUEST, estado(error));
        }
        controlador.cambiarEstado(3L, Map.of("estado", "ABIERTO"));
        verify(mockServicio).cambiarEstado(eq(3L), eq("ABIERTO"));
        verify(mockServicio, org.mockito.Mockito.times(1)).cambiarEstado(anyLong(), anyString());
    }
}
