package com.unigest.evaluacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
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

import com.unigest.grupo.Grupo;
import com.unigest.grupo.GrupoRepository;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EvaluacionServiceReglasTest {

    @Mock EvaluacionRepository evaluaciones;
    @Mock GrupoRepository grupos;
    @InjectMocks EvaluacionService servicio;

    private static EvaluacionRequest solicitud(long grupo, String ponderacion) {
        return new EvaluacionRequest(grupo, "  Parcial final  ", new BigDecimal(ponderacion), LocalDate.of(2027, 5, 20));
    }

    private Grupo grupo(String estado) {
        Grupo g = mock(Grupo.class);
        when(g.getId()).thenReturn(1L);
        when(g.getEstado()).thenReturn(estado);
        when(grupos.findById(1L)).thenReturn(Optional.of(g));
        return g;
    }

    private static Evaluacion existente(long id, String ponderacion, boolean publicada) {
        Evaluacion e = mock(Evaluacion.class, RETURNS_DEEP_STUBS);
        when(e.getId()).thenReturn(id);
        when(e.getPonderacion()).thenReturn(new BigDecimal(ponderacion));
        when(e.isPublicada()).thenReturn(publicada);
        when(e.getGrupo().getId()).thenReturn(1L);
        return e;
    }

    private static HttpStatus estado(ResponseStatusException e) {
        return HttpStatus.valueOf(e.getStatusCode().value());
    }

    @Test
    void listarUnGrupoQueNoExisteDa404() {
        when(grupos.findById(9L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, estado(assertThrows(ResponseStatusException.class, () -> servicio.listar(9L))));
    }

    @Test
    void noSeCreaEnUnGrupoEnBorrador() {
        grupo("BORRADOR");
        var error = assertThrows(ResponseStatusException.class, () -> servicio.crear(solicitud(1, "30")));
        assertEquals(HttpStatus.CONFLICT, estado(error));
        verify(evaluaciones, never()).save(any());
    }

    @Test
    void lasPonderacionesNoPasanDeCien() {
        grupo("ABIERTO");
        Evaluacion primera = existente(10, "60", false);
        Evaluacion segunda = existente(11, "30", false);
        when(evaluaciones.findByGrupoIdOrderByIdAsc(1L)).thenReturn(List.of(primera, segunda));

        var error = assertThrows(ResponseStatusException.class, () -> servicio.crear(solicitud(1, "10.01")));

        assertEquals("Las ponderaciones del grupo no pueden superar 100%", error.getReason());
        verify(evaluaciones, never()).save(any());
    }

    @Test
    void llegarJustoACienSeAceptaYElTituloSeLimpia() {
        Grupo g = grupo("CERRADO");
        Evaluacion primera = existente(10, "60", false);
        when(evaluaciones.findByGrupoIdOrderByIdAsc(1L)).thenReturn(List.of(primera));
        when(evaluaciones.save(any())).thenAnswer(invocacion -> invocacion.getArgument(0));

        servicio.crear(solicitud(1, "40"));

        var guardada = org.mockito.ArgumentCaptor.forClass(Evaluacion.class);
        verify(evaluaciones).save(guardada.capture());
        assertEquals("Parcial final", guardada.getValue().getTitulo());
        assertEquals(g, guardada.getValue().getGrupo());
    }

    @Test
    void alEditarNoSeCuentaDosVecesLaMismaEvaluacion() {
        Evaluacion editada = existente(10, "40", false);
        Evaluacion otra = existente(11, "60", false);
        when(evaluaciones.findById(10L)).thenReturn(Optional.of(editada));
        when(evaluaciones.findByGrupoIdOrderByIdAsc(1L)).thenReturn(List.of(editada, otra));

        servicio.editar(10L, solicitud(1, "40"));

        verify(editada).actualizar("Parcial final", new BigDecimal("40"), LocalDate.of(2027, 5, 20));
    }

    @Test
    void noSeEditaUnaPublicadaNiSeCambiaDeGrupo() {
        Evaluacion publicada = existente(10, "40", true);
        Evaluacion borrador = existente(11, "40", false);
        when(evaluaciones.findById(10L)).thenReturn(Optional.of(publicada));
        when(evaluaciones.findById(11L)).thenReturn(Optional.of(borrador));
        when(evaluaciones.findById(12L)).thenReturn(Optional.empty());

        assertEquals(HttpStatus.CONFLICT, estado(assertThrows(ResponseStatusException.class, () -> servicio.editar(10L, solicitud(1, "40")))));
        var otroGrupo = assertThrows(ResponseStatusException.class, () -> servicio.editar(11L, solicitud(2, "40")));
        assertEquals("No se puede cambiar el grupo de la evaluación", otroGrupo.getReason());
        assertEquals(HttpStatus.NOT_FOUND, estado(assertThrows(ResponseStatusException.class, () -> servicio.editar(12L, solicitud(1, "40")))));
        verify(borrador, never()).actualizar(any(), any(), any());
    }

    @Test
    void publicarExigeQueElGrupoSumeCienYNoRepetir() {
        Evaluacion yaPublicada = existente(10, "100", true);
        Evaluacion incompleta = existente(11, "70", false);
        when(evaluaciones.findById(10L)).thenReturn(Optional.of(yaPublicada));
        when(evaluaciones.findById(11L)).thenReturn(Optional.of(incompleta));
        when(evaluaciones.findByGrupoIdOrderByIdAsc(1L)).thenReturn(List.of(incompleta));

        assertEquals("La evaluación ya está publicada",
                assertThrows(ResponseStatusException.class, () -> servicio.publicar(10L)).getReason());
        assertEquals("Para publicar, los porcentajes del grupo deben sumar 100%",
                assertThrows(ResponseStatusException.class, () -> servicio.publicar(11L)).getReason());
        verify(incompleta, never()).publicar();
    }

    @Test
    void publicarConCienPorCiento() {
        Evaluacion completa = existente(11, "100", false);
        when(evaluaciones.findById(11L)).thenReturn(Optional.of(completa));
        when(evaluaciones.findByGrupoIdOrderByIdAsc(1L)).thenReturn(List.of(completa));

        servicio.publicar(11L);

        verify(completa).publicar();
    }
}
