package com.unigest.calificacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.unigest.evaluacion.Evaluacion;
import com.unigest.evaluacion.EvaluacionRepository;
import com.unigest.grupo.GrupoRepository;
import com.unigest.matricula.Matricula;
import com.unigest.matricula.MatriculaRepository;
import com.unigest.usuario.Usuario;
import com.unigest.usuario.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CalificacionServiceReglasTest {

    @Mock CalificacionRepository notas;
    @Mock HistorialCalificacionRepository historial;
    @Mock EvaluacionRepository evaluaciones;
    @Mock MatriculaRepository matriculas;
    @Mock GrupoRepository grupos;
    @Mock UsuarioRepository usuarios;
    @InjectMocks CalificacionService servicio;

    private static Matricula matricula(long id, long grupo, String estado) {
        Matricula m = mock(Matricula.class, RETURNS_DEEP_STUBS);
        when(m.getId()).thenReturn(id);
        when(m.getEstado()).thenReturn(estado);
        when(m.getGrupo().getId()).thenReturn(grupo);
        when(m.getEstudiante().getCodigo()).thenReturn("EST-" + id);
        when(m.getEstudiante().getUsuario().getNombres()).thenReturn("Ana");
        when(m.getEstudiante().getUsuario().getApellidos()).thenReturn("Pérez " + id);
        return m;
    }

    private static Evaluacion evaluacion(long id, long grupo, String ponderacion, boolean publicada) {
        Evaluacion e = mock(Evaluacion.class, RETURNS_DEEP_STUBS);
        when(e.getId()).thenReturn(id);
        when(e.getGrupo().getId()).thenReturn(grupo);
        when(e.getPonderacion()).thenReturn(new BigDecimal(ponderacion));
        when(e.isPublicada()).thenReturn(publicada);
        return e;
    }

    private static Calificacion nota(long id, Matricula m, Evaluacion e, String valor) {
        Calificacion c = mock(Calificacion.class);
        when(c.getId()).thenReturn(id);
        when(c.getMatricula()).thenReturn(m);
        when(c.getEvaluacion()).thenReturn(e);
        when(c.getNota()).thenReturn(new BigDecimal(valor));
        return c;
    }

    private void prepararGuardar(Matricula m) {
        Evaluacion e = evaluacion(5, 1, "100", true);
        when(evaluaciones.findById(5L)).thenReturn(Optional.of(e));
        when(matriculas.findById(m.getId())).thenReturn(Optional.of(m));
    }

    @Test
    void unaNotaNuevaSeGuarda() {
        Matricula m = matricula(9, 1, "ACTIVA");
        prepararGuardar(m);
        when(notas.findByMatriculaIdAndEvaluacionId(9L, 5L)).thenReturn(Optional.empty());
        when(notas.save(any())).thenAnswer(invocacion -> invocacion.getArgument(0));

        NotaEstudianteResponse respuesta = servicio.guardar(new CalificacionRequest(9L, 5L, new BigDecimal("4.50"), null), "admin@unigest.local");

        assertEquals(new BigDecimal("4.50"), respuesta.nota());
        assertEquals("Ana Pérez 9", respuesta.estudianteNombre());
        verify(historial, never()).save(any());
    }

    @Test
    void ceroDecimalesDeMasNoSonUnError() {
        Matricula m = matricula(9, 1, "ACTIVA");
        prepararGuardar(m);
        when(notas.findByMatriculaIdAndEvaluacionId(9L, 5L)).thenReturn(Optional.empty());
        when(notas.save(any())).thenAnswer(invocacion -> invocacion.getArgument(0));

        assertEquals(0, new BigDecimal("4.5").compareTo(
                servicio.guardar(new CalificacionRequest(9L, 5L, new BigDecimal("4.500"), null), "admin@unigest.local").nota()));
    }

    @Test
    void laMismaNotaNoDejaHistorial() {
        Matricula m = matricula(9, 1, "ACTIVA");
        prepararGuardar(m);
        Calificacion existente = nota(70, m, null, "3.00");
        when(notas.findByMatriculaIdAndEvaluacionId(9L, 5L)).thenReturn(Optional.of(existente));

        servicio.guardar(new CalificacionRequest(9L, 5L, new BigDecimal("3.0"), null), "admin@unigest.local");

        verify(historial, never()).save(any());
        verify(existente, never()).actualizar(any());
        verify(notas, never()).save(any());
    }

    @Test
    void corregirConMotivoDejaHistorialYCambiaLaNota() {
        Matricula m = matricula(9, 1, "ACTIVA");
        prepararGuardar(m);
        Calificacion existente = nota(70, m, null, "3.00");
        when(notas.findByMatriculaIdAndEvaluacionId(9L, 5L)).thenReturn(Optional.of(existente));
        when(usuarios.findByCorreoIgnoreCase("admin@unigest.local")).thenReturn(Optional.of(mock(Usuario.class)));

        servicio.guardar(new CalificacionRequest(9L, 5L, new BigDecimal("4.00"), "  Error al digitar  "), "admin@unigest.local");

        verify(historial).save(any(HistorialCalificacion.class));
        verify(existente).actualizar(new BigDecimal("4.00"));
    }

    @Test
    void corregirSinMotivoOConAdministradorInexistenteSeRechaza() {
        Matricula m = matricula(9, 1, "ACTIVA");
        prepararGuardar(m);
        Calificacion existente = nota(70, m, null, "3.00");
        when(notas.findByMatriculaIdAndEvaluacionId(9L, 5L)).thenReturn(Optional.of(existente));
        when(usuarios.findByCorreoIgnoreCase("fantasma@unigest.local")).thenReturn(Optional.empty());

        var sinMotivo = assertThrows(ResponseStatusException.class, () -> servicio.guardar(
                new CalificacionRequest(9L, 5L, new BigDecimal("4.00"), null), "admin@unigest.local"));
        var sinAdministrador = assertThrows(ResponseStatusException.class, () -> servicio.guardar(
                new CalificacionRequest(9L, 5L, new BigDecimal("4.00"), "corrección"), "fantasma@unigest.local"));

        assertEquals(HttpStatus.BAD_REQUEST, sinMotivo.getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, sinAdministrador.getStatusCode());
        verify(historial, never()).save(any());
    }

    @Test
    void evaluacionOMatriculaQueNoExistenDan404() {
        when(evaluaciones.findById(5L)).thenReturn(Optional.empty());
        var sinEvaluacion = assertThrows(ResponseStatusException.class, () -> servicio.guardar(
                new CalificacionRequest(9L, 5L, new BigDecimal("4.00"), null), "admin@unigest.local"));
        assertEquals(HttpStatus.NOT_FOUND, sinEvaluacion.getStatusCode());

        Evaluacion existente = evaluacion(5, 1, "100", true);
        when(evaluaciones.findById(5L)).thenReturn(Optional.of(existente));
        when(matriculas.findById(9L)).thenReturn(Optional.empty());
        var sinMatricula = assertThrows(ResponseStatusException.class, () -> servicio.guardar(
                new CalificacionRequest(9L, 5L, new BigDecimal("4.00"), null), "admin@unigest.local"));
        assertEquals(HttpStatus.NOT_FOUND, sinMatricula.getStatusCode());
    }

    @Test
    void listarMuestraQuienTieneNotaYQuienNo() {
        Evaluacion e = evaluacion(5, 1, "100", true);
        Matricula conNota = matricula(9, 1, "ACTIVA");
        Matricula sinNota = matricula(10, 1, "ACTIVA");
        when(evaluaciones.findById(5L)).thenReturn(Optional.of(e));
        Calificacion calificada = nota(70, conNota, e, "4.20");
        when(notas.findByEvaluacionId(5L)).thenReturn(List.of(calificada));
        when(matriculas.findByGrupoIdOrderByIdAsc(1L)).thenReturn(List.of(conNota, sinNota));

        List<NotaEstudianteResponse> lista = servicio.listar(5L);

        assertEquals(new BigDecimal("4.20"), lista.get(0).nota());
        assertEquals(70L, lista.get(0).calificacionId());
        assertNull(lista.get(1).nota());
        assertNull(lista.get(1).calificacionId());
    }

    @Test
    void definitivasDeUnGrupoQueNoExisteDan404() {
        when(grupos.existsById(3L)).thenReturn(false);
        var error = assertThrows(ResponseStatusException.class, () -> servicio.definitivas(3L));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    @Test
    void laDefinitivaSoloSaleConTodoCompletoYSinRetirados() {
        Evaluacion parcial = evaluacion(1, 1, "40", true);
        Evaluacion final_ = evaluacion(2, 1, "60", true);
        Matricula aprobado = matricula(9, 1, "ACTIVA");
        Matricula reprobado = matricula(10, 1, "ACTIVA");
        Matricula incompleto = matricula(11, 1, "ACTIVA");
        Matricula retirado = matricula(12, 1, "RETIRADA");
        when(grupos.existsById(1L)).thenReturn(true);
        when(evaluaciones.findByGrupoIdOrderByIdAsc(1L)).thenReturn(List.of(parcial, final_));
        List<Calificacion> todas = List.of(
                nota(1, aprobado, parcial, "4.50"), nota(2, aprobado, final_, "3.50"),
                nota(3, reprobado, parcial, "2.00"), nota(4, reprobado, final_, "2.50"),
                nota(5, incompleto, parcial, "5.00"),
                nota(6, retirado, parcial, "5.00"), nota(7, retirado, final_, "5.00"));
        when(notas.findByGrupoId(1L)).thenReturn(todas);
        when(matriculas.findByGrupoIdOrderByIdAsc(1L)).thenReturn(List.of(aprobado, reprobado, incompleto, retirado));

        List<DefinitivaResponse> definitivas = servicio.definitivas(1L);

        assertEquals(3, definitivas.size());
        assertEquals(new BigDecimal("3.90"), definitivas.get(0).definitiva());
        assertTrue(definitivas.get(0).aprobado());
        assertEquals(new BigDecimal("2.30"), definitivas.get(1).definitiva());
        assertFalse(definitivas.get(1).aprobado());
        assertNull(definitivas.get(2).definitiva());
        assertNull(definitivas.get(2).aprobado());
    }

    @Test
    void sinEvaluacionesPublicadasOQueSumenCienNoHayDefinitivas() {
        Matricula m = matricula(9, 1, "ACTIVA");
        when(grupos.existsById(1L)).thenReturn(true);
        when(matriculas.findByGrupoIdOrderByIdAsc(1L)).thenReturn(List.of(m));

        when(evaluaciones.findByGrupoIdOrderByIdAsc(1L)).thenReturn(List.of());
        assertNull(servicio.definitivas(1L).get(0).definitiva());

        Evaluacion sinPublicar = evaluacion(1, 1, "100", false);
        when(evaluaciones.findByGrupoIdOrderByIdAsc(1L)).thenReturn(List.of(sinPublicar));
        Calificacion notaSinPublicar = nota(1, m, sinPublicar, "4.00");
        when(notas.findByGrupoId(1L)).thenReturn(List.of(notaSinPublicar));
        assertNull(servicio.definitivas(1L).get(0).definitiva());

        Evaluacion incompleta = evaluacion(2, 1, "80", true);
        when(evaluaciones.findByGrupoIdOrderByIdAsc(1L)).thenReturn(List.of(incompleta));
        Calificacion notaIncompleta = nota(2, m, incompleta, "4.00");
        when(notas.findByGrupoId(1L)).thenReturn(List.of(notaIncompleta));
        assertNull(servicio.definitivas(1L).get(0).definitiva());
    }
}
