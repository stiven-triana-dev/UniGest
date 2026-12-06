package com.unigest.config;

import com.unigest.grupo.GrupoController;
import com.unigest.grupo.GrupoService;
import com.unigest.usuario.UsuarioRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GrupoController.class)
@Import(SecurityConfig.class)
class GrupoAutorizacionTest {

    private static final String RUTA = "/api/v1/grupos";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GrupoService grupoService;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    @Test
    void administradorFiltraGruposPorPeriodoYEstado() throws Exception {
        when(grupoService.listar("prog", 2L, "ABIERTO", 0, 10)).thenReturn(Page.empty());

        mockMvc.perform(get(RUTA)
                .param("buscar", "prog")
                .param("periodoId", "2")
                .param("estado", "ABIERTO")
                .with(user("admin@unigest.local").roles("ADMIN")))
                .andExpect(status().isOk());

        verify(grupoService).listar("prog", 2L, "ABIERTO", 0, 10);
    }

    @Test
    void docenteNoPuedeListarGrupos() throws Exception {
        mockMvc.perform(get(RUTA)
                .with(user("docente@unigest.local").roles("DOCENTE")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(grupoService);
    }

    @Test
    void estudianteNoPuedeListarGrupos() throws Exception {
        mockMvc.perform(get(RUTA)
                .with(user("estudiante@unigest.local").roles("ESTUDIANTE")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(grupoService);
    }

    @Test
    void periodoNoPositivoEsRechazado() throws Exception {
        mockMvc.perform(get(RUTA)
                .param("periodoId", "0")
                .with(user("admin@unigest.local").roles("ADMIN")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(grupoService);
    }

    @Test
    void tamanoCeroEsRechazado() throws Exception {
        mockMvc.perform(get(RUTA)
                .param("tamano", "0")
                .with(user("admin@unigest.local").roles("ADMIN")))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(grupoService);
    }
}
