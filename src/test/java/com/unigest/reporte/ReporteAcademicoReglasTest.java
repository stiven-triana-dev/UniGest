package com.unigest.reporte;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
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

import com.unigest.calificacion.Calificacion;
import com.unigest.calificacion.CalificacionRepository;
import com.unigest.estudiante.Estudiante;
import com.unigest.estudiante.EstudianteRepository;
import com.unigest.evaluacion.Evaluacion;
import com.unigest.evaluacion.EvaluacionRepository;
import com.unigest.grupo.Grupo;
import com.unigest.grupo.GrupoRepository;
import com.unigest.matricula.Matricula;
import com.unigest.matricula.MatriculaRepository;
import com.unigest.periodo.Periodo;
import com.unigest.periodo.PeriodoRepository;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReporteAcademicoReglasTest {

    @Mock GrupoRepository grupos;
    @Mock PeriodoRepository periodos;
    @Mock EstudianteRepository estudiantes;
    @Mock MatriculaRepository matriculas;
    @Mock EvaluacionRepository evaluaciones;
    @Mock CalificacionRepository calificaciones;
    @InjectMocks ReporteAcademicoService servicio;

    private Estudiante estudiante;

    private Estudiante estudiante() {
        Estudiante e = mock(Estudiante.class, RETURNS_DEEP_STUBS);
        when(e.getId()).thenReturn(4L);
        when(e.getCodigo()).thenReturn("EST-4");
        when(e.getUsuario().getNombres()).thenReturn("Ana");
        when(e.getUsuario().getApellidos()).thenReturn("Pérez");
        when(e.getPrograma().getNombre()).thenReturn("Ingeniería de Sistemas");
        return e;
    }

    private Periodo periodo(long id) {
        Periodo p = mock(Periodo.class);
        when(p.getId()).thenReturn(id);
        when(p.getNombre()).thenReturn("2027-1");
        when(periodos.findById(id)).thenReturn(Optional.of(p));
        return p;
    }

    private Matricula matricula(long id, long grupoId, long periodoId, String estado, String asignatura, String grupoCodigo) {
        Matricula m = mock(Matricula.class, RETURNS_DEEP_STUBS);
        when(m.getId()).thenReturn(id);
        when(m.getEstado()).thenReturn(estado);
        when(m.getEstudiante()).thenReturn(estudiante);
        Grupo g = m.getGrupo();
        when(g.getId()).thenReturn(grupoId);
        when(g.getCodigo()).thenReturn(grupoCodigo);
        when(g.getPeriodo().getId()).thenReturn(periodoId);
        when(g.getAsignatura().getCodigo()).thenReturn(asignatura.substring(0, 3).toUpperCase());
        when(g.getAsignatura().getNombre()).thenReturn(asignatura);
        when(g.getAsignatura().getCreditos()).thenReturn((short) 3);
        return m;
    }

    private Evaluacion evaluacion(long id, String peso, boolean publicada) {
        Evaluacion e = mock(Evaluacion.class);
        when(e.getId()).thenReturn(id);
        when(e.getTitulo()).thenReturn("Parcial " + id);
        when(e.getPonderacion()).thenReturn(new BigDecimal(peso));
        when(e.isPublicada()).thenReturn(publicada);
        return e;
    }

    private Calificacion nota(long matriculaId, long evaluacionId, String valor) {
        Calificacion c = mock(Calificacion.class, RETURNS_DEEP_STUBS);
        when(c.getMatricula().getId()).thenReturn(matriculaId);
        when(c.getEvaluacion().getId()).thenReturn(evaluacionId);
        when(c.getNota()).thenReturn(new BigDecimal(valor));
        return c;
    }

    @Test
    void loQueNoExisteDa404() {
        when(grupos.findById(1L)).thenReturn(Optional.empty());
        when(periodos.findById(2L)).thenReturn(Optional.empty());
        when(estudiantes.findById(3L)).thenReturn(Optional.empty());

        for (var llamada : List.<org.junit.jupiter.api.function.Executable>of(
                () -> servicio.reporteGrupo(1L),
                () -> servicio.estudiantesPeriodo(2L),
                () -> servicio.boletin(3L, 2L))) {
            var error = assertThrows(ResponseStatusException.class, llamada);
            assertEquals(HttpStatus.NOT_FOUND.value(), error.getStatusCode().value());
        }
    }

    @Test
    void elBoletinDeUnPeriodoQueNoExisteDa404() {
        estudiante = estudiante();
        when(estudiantes.findById(4L)).thenReturn(Optional.of(estudiante));
        when(periodos.findById(2L)).thenReturn(Optional.empty());

        var error = assertThrows(ResponseStatusException.class, () -> servicio.boletin(4L, 2L));
        assertEquals("Período académico no encontrado", error.getReason());
    }

    @Test
    void elBoletinSoloTraeMateriasDelPeriodoActivasOFinalizadasYOrdenadas() {
        estudiante = estudiante();
        when(estudiantes.findById(4L)).thenReturn(Optional.of(estudiante));
        periodo(2L);
        Matricula redes = matricula(1, 10, 2, "ACTIVA", "redes", "G2");
        Matricula algebraG2 = matricula(2, 11, 2, "FINALIZADA", "álgebra", "G2");
        Matricula algebraG1 = matricula(3, 12, 2, "ACTIVA", "Álgebra", "G1");
        Matricula retirada = matricula(4, 13, 2, "RETIRADA", "Bases de datos", "G1");
        Matricula otroPeriodo = matricula(5, 14, 9, "ACTIVA", "Cálculo", "G1");
        when(matriculas.findByEstudianteIdOrderByIdAsc(4L)).thenReturn(List.of(redes, algebraG2, algebraG1, retirada, otroPeriodo));
        when(evaluaciones.findByGrupoIdOrderByIdAsc(org.mockito.ArgumentMatchers.anyLong())).thenReturn(List.of());

        var boletin = servicio.boletin(4L, 2L);

        assertEquals(List.of("Álgebra|G1", "álgebra|G2", "redes|G2"),
                boletin.materias().stream().map(m -> m.nombre() + "|" + m.grupoCodigo()).toList());
        assertEquals("Ingeniería de Sistemas", boletin.programa());
        assertEquals(3, boletin.resumen().total());
        assertEquals(3, boletin.resumen().pendientes());
        assertNull(boletin.resumen().promedio());
    }

    @Test
    void losEstudiantesDelPeriodoSeOrdenanComoEnEspanol() {
        periodo(2L);
        Estudiante alvaro = mock(Estudiante.class, RETURNS_DEEP_STUBS);
        when(alvaro.getId()).thenReturn(1L);
        when(alvaro.getUsuario().getNombres()).thenReturn("Álvaro");
        when(alvaro.getUsuario().getApellidos()).thenReturn("Díaz");
        Estudiante beatriz = mock(Estudiante.class, RETURNS_DEEP_STUBS);
        when(beatriz.getId()).thenReturn(2L);
        when(beatriz.getUsuario().getNombres()).thenReturn("beatriz");
        when(beatriz.getUsuario().getApellidos()).thenReturn("Ruiz");
        Matricula deBeatriz = mock(Matricula.class);
        when(deBeatriz.getEstado()).thenReturn("FINALIZADA");
        when(deBeatriz.getEstudiante()).thenReturn(beatriz);
        Matricula deAlvaro = mock(Matricula.class);
        when(deAlvaro.getEstado()).thenReturn("ACTIVA");
        when(deAlvaro.getEstudiante()).thenReturn(alvaro);
        when(matriculas.findByGrupoPeriodoIdOrderByIdAsc(2L)).thenReturn(List.of(deBeatriz, deAlvaro));

        assertEquals(List.of("Álvaro Díaz", "beatriz Ruiz"),
                servicio.estudiantesPeriodo(2L).stream().map(e -> e.nombre()).toList());
    }

    @Test
    void elBoletinCalculaAprobadasReprobadasYPromedio() {
        estudiante = estudiante();
        when(estudiantes.findById(4L)).thenReturn(Optional.of(estudiante));
        periodo(2L);
        Matricula aprobada = matricula(1, 10, 2, "ACTIVA", "Redes", "G1");
        Matricula reprobada = matricula(2, 11, 2, "FINALIZADA", "Álgebra", "G1");
        when(matriculas.findByEstudianteIdOrderByIdAsc(4L)).thenReturn(List.of(aprobada, reprobada));
        Evaluacion unica10 = evaluacion(100, "100", true);
        Evaluacion unica11 = evaluacion(110, "100", true);
        when(evaluaciones.findByGrupoIdOrderByIdAsc(10L)).thenReturn(List.of(unica10));
        when(evaluaciones.findByGrupoIdOrderByIdAsc(11L)).thenReturn(List.of(unica11));
        Calificacion notaRedes = nota(1, 100, "4.00");
        Calificacion notaAlgebra = nota(2, 110, "2.00");
        when(calificaciones.findByGrupoId(10L)).thenReturn(List.of(notaRedes));
        when(calificaciones.findByGrupoId(11L)).thenReturn(List.of(notaAlgebra));

        var resumen = servicio.boletin(4L, 2L).resumen();

        assertEquals(2, resumen.completas());
        assertEquals(1, resumen.aprobadas());
        assertEquals(1, resumen.reprobadas());
        assertEquals(0, resumen.pendientes());
        assertEquals(new BigDecimal("3.00"), resumen.promedio());
    }

    @Test
    void sinActividadesOConPonderacionIncompletaNoHayDefinitiva() {
        estudiante = estudiante();
        Grupo grupo = mock(Grupo.class, RETURNS_DEEP_STUBS);
        when(grupo.getId()).thenReturn(10L);
        when(grupos.findById(10L)).thenReturn(Optional.of(grupo));
        Matricula activa = matricula(1, 10, 2, "ACTIVA", "Redes", "G1");
        when(matriculas.findByGrupoIdOrderByIdAsc(10L)).thenReturn(List.of(activa));

        when(evaluaciones.findByGrupoIdOrderByIdAsc(10L)).thenReturn(List.of());
        var sinActividades = servicio.reporteGrupo(10L);
        assertNull(sinActividades.estudiantes().get(0).definitiva());
        assertNull(sinActividades.estudiantes().get(0).aprobado());

        Evaluacion incompleta = evaluacion(100, "70", true);
        when(evaluaciones.findByGrupoIdOrderByIdAsc(10L)).thenReturn(List.of(incompleta));
        Calificacion calificada = nota(1, 100, "5.00");
        when(calificaciones.findByGrupoId(10L)).thenReturn(List.of(calificada));
        var conSetenta = servicio.reporteGrupo(10L);
        assertNull(conSetenta.estudiantes().get(0).definitiva());
        assertEquals(1, conSetenta.resumen().pendientes());
    }

    @Test
    void enElReporteDelGrupoUnReprobadoCuentaComoReprobado() {
        estudiante = estudiante();
        Grupo grupo = mock(Grupo.class, RETURNS_DEEP_STUBS);
        when(grupo.getId()).thenReturn(10L);
        when(grupos.findById(10L)).thenReturn(Optional.of(grupo));
        Matricula activa = matricula(1, 10, 2, "ACTIVA", "Redes", "G1");
        when(matriculas.findByGrupoIdOrderByIdAsc(10L)).thenReturn(List.of(activa));
        Evaluacion unica = evaluacion(100, "100", true);
        when(evaluaciones.findByGrupoIdOrderByIdAsc(10L)).thenReturn(List.of(unica));
        Calificacion baja = nota(1, 100, "2.99");
        when(calificaciones.findByGrupoId(10L)).thenReturn(List.of(baja));

        var reporte = servicio.reporteGrupo(10L);

        assertFalse(reporte.estudiantes().get(0).aprobado());
        assertEquals(1, reporte.resumen().reprobadas());
        assertTrue(reporte.evaluaciones().get(0).publicada());
    }
}
