package com.unigest.config;

import com.unigest.usuario.CuentaAccesoService;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "ENCABEZADO_IP_CLIENTE=CF-Connecting-IP")
@AutoConfigureMockMvc
@Transactional
class SeguridadIntegracionTest {
    private static final String CLAVE = "ClaveFicticia-2026";
    private static final String NUEVA = "OtraClaveFicticia-2026";
    private static final String MI_ESPACIO = "/api/v1/mi-espacio";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired CuentaAccesoService cuentas;
    @Autowired jakarta.persistence.EntityManager em;

    private String unico;
    private String ip;
    private int contador;

    private record Cuenta(Long id, String correo) { }
    private record Curso(Cuenta docente, Cuenta estudiante, Long grupo, Long matricula, Long periodo) { }

    @BeforeEach
    void preparar() {
        unico = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        ip = "2001:db8:" + unico.substring(0, 4) + ":" + unico.substring(4, 8) + "::1";
    }

    private Cuenta usuario(String rol) {
        String marca = unico + (++contador);
        String correo = marca + "@example.test";
        Long id = jdbc.queryForObject("""
            INSERT INTO usuarios (nombres, apellidos, correo, clave_hash, activo)
            VALUES ('Prueba', 'Seguridad', ?, ?, true) RETURNING id
            """, Long.class, correo, encoder.encode(CLAVE));
        jdbc.update("INSERT INTO usuario_roles (usuario_id, rol_id) SELECT ?, id FROM roles WHERE codigo = ?", id, rol);
        if ("DOCENTE".equals(rol))
            jdbc.update("""
                INSERT INTO docentes (usuario_id, codigo, documento, fecha_vinculacion)
                VALUES (?, ?, ?, CURRENT_DATE)
                """, id, "D" + marca, "DD" + marca);
        if ("ESTUDIANTE".equals(rol))
            jdbc.update("""
                INSERT INTO estudiantes (usuario_id, codigo, documento, programa_id, fecha_ingreso)
                SELECT ?, ?, ?, MIN(id), CURRENT_DATE FROM programas
                """, id, "E" + marca, "DE" + marca);
        return new Cuenta(id, correo);
    }

    private Curso curso() {
        Cuenta docente = usuario("DOCENTE");
        Cuenta estudiante = usuario("ESTUDIANTE");
        Long periodo = jdbc.queryForObject("SELECT MIN(id) FROM periodos", Long.class);
        Long grupo = jdbc.queryForObject("""
            INSERT INTO grupos (asignatura_id, docente_id, periodo_id, codigo, cupo, estado)
            SELECT MIN(id), ?, ?, ?, 10, 'ABIERTO' FROM asignaturas RETURNING id
            """, Long.class, docente.id(), periodo, "G" + unico + contador);
        Long matricula = jdbc.queryForObject("""
            INSERT INTO matriculas (estudiante_id, grupo_id, estado)
            VALUES (?, ?, 'ACTIVA') RETURNING id
            """, Long.class, estudiante.id(), grupo);
        return new Curso(docente, estudiante, grupo, matricula, periodo);
    }

    private Long evaluacion(Curso curso, String titulo, int ponderacion, boolean publicada) {
        return jdbc.queryForObject("""
            INSERT INTO evaluaciones (grupo_id, titulo, ponderacion, publicada)
            VALUES (?, ?, ?, ?) RETURNING id
            """, Long.class, curso.grupo(), titulo, ponderacion, publicada);
    }

    private void nota(Curso curso, Long evaluacion, String valor) {
        jdbc.update("INSERT INTO calificaciones (matricula_id, evaluacion_id, grupo_id, nota) VALUES (?, ?, ?, ?::numeric)",
            curso.matricula(), evaluacion, curso.grupo(), valor);
    }

    private ResultActions entrar(String correo, String clave, String desde) throws Exception {
        return mvc.perform(post("/api/v1/auth/login").with(csrf())
            .header("CF-Connecting-IP", desde)
            .param("username", correo).param("password", clave));
    }

    private MockHttpSession sesion(Cuenta cuenta, String clave) throws Exception {
        return (MockHttpSession) entrar(cuenta.correo(), clave, ip).andExpect(status().isOk())
            .andReturn().getRequest().getSession(false);
    }

    private ResultActions pedir(MockHttpServletRequestBuilder peticion, MockHttpSession sesion) throws Exception {
        em.flush();
        em.clear();
        return mvc.perform(peticion.session(sesion).with(csrf()));
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder peticion, String cuerpo) {
        return peticion.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }

    private ResultActions cambiarClave(MockHttpSession sesion, String actual, String nueva) throws Exception {
        return pedir(json(post("/api/v1/auth/cambiar-clave"),
            "{\"actual\":\"%s\",\"nueva\":\"%s\"}".formatted(actual, nueva)), sesion);
    }

    @Test
    void adivinarLaClaveDeUnaCuentaSeBloqueaSinCerrarlaParaLosDemas() throws Exception {
        Cuenta cuenta = usuario("ESTUDIANTE");
        for (int i = 0; i < 10; i++) entrar(cuenta.correo(), "Falsa-" + i, ip).andExpect(status().isUnauthorized());
        entrar(cuenta.correo().toUpperCase(), CLAVE, ip).andExpect(status().isTooManyRequests())
            .andExpect(header().exists("Retry-After"));
        entrar(cuenta.correo(), CLAVE, ip.replace("::1", "::99")).andExpect(status().isTooManyRequests());
        entrar(usuario("ESTUDIANTE").correo(), CLAVE, ip).andExpect(status().isOk());
        entrar(cuenta.correo(), CLAVE, "203.0.113.77").andExpect(status().isOk());
    }

    @Test
    void probarMuchasCuentasDesdeElMismoLugarSeBloquea() throws Exception {
        for (int i = 0; i < 50; i++)
            entrar(unico + "x" + i + "@example.test", "Falsa-1", ip).andExpect(status().isUnauthorized());
        entrar(unico + "otra@example.test", "Falsa-1", ip).andExpect(status().isTooManyRequests());
    }

    @Test
    void entrarBienNoGastaIntentosNiReiniciaLosFallidos() throws Exception {
        Cuenta cuenta = usuario("ESTUDIANTE");
        for (int i = 0; i < 9; i++) entrar(cuenta.correo(), "Falsa-" + i, ip).andExpect(status().isUnauthorized());
        for (int i = 0; i < 3; i++) entrar(cuenta.correo(), CLAVE, ip).andExpect(status().isOk());
        entrar(cuenta.correo(), "Falsa-9", ip).andExpect(status().isUnauthorized());
        entrar(cuenta.correo(), CLAVE, ip).andExpect(status().isTooManyRequests());
    }

    @Test
    void conUnaSesionAbiertaNoSePuedeAdivinarLaClaveActual() throws Exception {
        MockHttpSession sesion = sesion(usuario("ESTUDIANTE"), CLAVE);
        for (int i = 0; i < 10; i++) cambiarClave(sesion, "Falsa-" + i, NUEVA).andExpect(status().isBadRequest());
        cambiarClave(sesion, CLAVE, NUEVA).andExpect(status().isTooManyRequests());
    }

    @Test
    void cambiarLaClaveCierraLasOtrasSesionesYConservaLaActual() throws Exception {
        Cuenta cuenta = usuario("ESTUDIANTE");
        MockHttpSession robada = sesion(cuenta, CLAVE);
        MockHttpSession propia = sesion(cuenta, CLAVE);
        cambiarClave(propia, CLAVE, NUEVA).andExpect(status().isNoContent());
        pedir(get("/api/v1/auth/me"), propia).andExpect(status().isOk());
        pedir(get(MI_ESPACIO + "/estudiante/periodos"), robada).andExpect(status().isUnauthorized());
        assertTrue(robada.isInvalid());
    }

    @Test
    void emitirUnaClaveTemporalCierraLasSesionesAbiertas() throws Exception {
        Cuenta docente = usuario("DOCENTE");
        MockHttpSession vieja = sesion(docente, CLAVE);
        MockHttpSession admin = sesion(usuario("ADMIN"), CLAVE);
        pedir(post("/api/v1/admin/accesos/" + docente.id() + "/credencial"), admin).andExpect(status().isOk());
        pedir(get("/api/v1/auth/me"), vieja).andExpect(status().isUnauthorized());
    }

    @Test
    void unaCuentaDesactivadaPierdeSuSesion() throws Exception {
        Cuenta docente = usuario("DOCENTE");
        MockHttpSession vieja = sesion(docente, CLAVE);
        MockHttpSession admin = sesion(usuario("ADMIN"), CLAVE);
        pedir(delete("/api/v1/docentes/" + docente.id()), admin).andExpect(status().is2xxSuccessful());
        pedir(get("/api/v1/auth/me"), vieja).andExpect(status().isUnauthorized());
        entrar(docente.correo(), CLAVE, ip).andExpect(status().isUnauthorized());
    }

    @Test
    void unaSesionNoPasaAOtraPersonaSiSuCorreoSeReutiliza() throws Exception {
        Cuenta anterior = usuario("ESTUDIANTE");
        MockHttpSession sesion = sesion(anterior, CLAVE);
        Curso curso = curso();
        jdbc.update("UPDATE usuarios SET correo = ? WHERE id = ?", "nuevo-" + anterior.correo(), anterior.id());
        jdbc.update("UPDATE usuarios SET correo = ? WHERE id = ?", anterior.correo(), curso.estudiante().id());
        pedir(get(MI_ESPACIO + "/estudiante/boletin").param("periodoId", curso.periodo().toString()), sesion)
            .andExpect(status().isUnauthorized());
    }

    @Test
    void laClaveTemporalNoPermiteVerNotas() throws Exception {
        Curso curso = curso();
        String temporal = cuentas.emitir(curso.estudiante().id()).claveTemporal();
        em.flush();
        MockHttpSession sesion = sesion(curso.estudiante(), temporal);
        pedir(get(MI_ESPACIO + "/estudiante/periodos"), sesion).andExpect(status().isForbidden());
        pedir(get(MI_ESPACIO + "/estudiante/boletin").param("periodoId", curso.periodo().toString()), sesion)
            .andExpect(status().isForbidden());
        cambiarClave(sesion, temporal, NUEVA).andExpect(status().isNoContent());
        pedir(get(MI_ESPACIO + "/estudiante/periodos"), sesion).andExpect(status().isOk());
    }

    @Test
    void unDocenteNoVeNiTocaLosGruposDeOtro() throws Exception {
        Curso ajeno = curso();
        Long evaluacion = evaluacion(ajeno, "Parcial", 100, false);
        nota(ajeno, evaluacion, "4.50");
        Curso propio = curso();
        Long mia = evaluacion(propio, "Quiz", 100, false);
        MockHttpSession intruso = sesion(propio.docente(), CLAVE);
        String base = MI_ESPACIO + "/docente";
        String datos = "{\"grupoId\":%d,\"titulo\":\"Cambiada\",\"ponderacion\":10}";
        pedir(get(base + "/grupos/" + ajeno.grupo() + "/reporte"), intruso).andExpect(status().isNotFound());
        pedir(get(base + "/grupos/" + ajeno.grupo() + "/evaluaciones"), intruso).andExpect(status().isNotFound());
        pedir(get(base + "/evaluaciones/" + evaluacion + "/notas"), intruso).andExpect(status().isNotFound());
        pedir(json(post(base + "/evaluaciones"), datos.formatted(ajeno.grupo())), intruso).andExpect(status().isNotFound());
        pedir(json(put(base + "/evaluaciones/" + evaluacion), datos.formatted(ajeno.grupo())), intruso)
            .andExpect(status().isNotFound());
        pedir(json(put(base + "/evaluaciones/" + evaluacion), datos.formatted(propio.grupo())), intruso)
            .andExpect(status().isNotFound());
        pedir(patch(base + "/evaluaciones/" + evaluacion + "/publicar"), intruso).andExpect(status().isNotFound());
        String nota = "{\"matriculaId\":%d,\"evaluacionId\":%d,\"nota\":5,\"motivo\":\"x\"}";
        pedir(json(post(base + "/calificaciones"), nota.formatted(ajeno.matricula(), evaluacion)), intruso)
            .andExpect(status().isNotFound());
        pedir(json(post(base + "/calificaciones"), nota.formatted(ajeno.matricula(), mia)), intruso)
            .andExpect(status().isConflict());
        assertEquals("4.50", jdbc.queryForObject("SELECT nota::text FROM calificaciones WHERE evaluacion_id = ?",
            String.class, evaluacion));
    }

    @Test
    void elEstudianteNoVeNiPuedeDeducirNotasSinPublicar() throws Exception {
        Curso curso = curso();
        nota(curso, evaluacion(curso, "Publicada", 50, true), "3.00");
        nota(curso, evaluacion(curso, "Oculta", 50, false), "1.23");
        pedir(get(MI_ESPACIO + "/estudiante/boletin").param("periodoId", curso.periodo().toString()),
            sesion(curso.estudiante(), CLAVE))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.materias[0].notas", hasSize(1)))
            .andExpect(jsonPath("$.materias[0].definitiva").value(nullValue()))
            .andExpect(jsonPath("$.resumen.promedio").value(nullValue()))
            .andExpect(content().string(not(containsString("1.23"))))
            .andExpect(content().string(not(containsString("Oculta"))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/estudiantes", "/docentes", "/grupos", "/periodos", "/matriculas/1", "/evaluaciones/grupo/1",
        "/calificaciones/evaluacion/1", "/calificaciones/definitivas/grupo/1", "/reportes/grupos/1",
        "/reportes/boletines/estudiantes/1?periodoId=1", "/estudiantes/", "/no-existe"})
    void soloLaAdministracionEntraALasRutasGenerales(String ruta) throws Exception {
        mvc.perform(get("/api/v1" + ruta)).andExpect(status().isUnauthorized());
        for (String rol : new String[] {"DOCENTE", "ESTUDIANTE"})
            pedir(get("/api/v1" + ruta), sesion(usuario(rol), CLAVE)).andExpect(status().isForbidden());
    }

    @Test
    void nadieSinPermisoEmiteClavesNiSeEmitenParaAdministradores() throws Exception {
        Cuenta admin = usuario("ADMIN");
        String ruta = "/api/v1/admin/accesos/" + admin.id() + "/credencial";
        mvc.perform(post(ruta).with(csrf())).andExpect(status().isUnauthorized());
        pedir(post(ruta), sesion(usuario("DOCENTE"), CLAVE)).andExpect(status().isForbidden());
        pedir(post(ruta), sesion(admin, CLAVE)).andExpect(status().isForbidden());
    }

    @Test
    void otraPaginaNoPuedeEnviarPeticionesConLaSesion() throws Exception {
        MockHttpSession admin = sesion(usuario("ADMIN"), CLAVE);
        mvc.perform(delete("/api/v1/docentes/1").session(admin)).andExpect(status().isForbidden());
        mvc.perform(get("/panel/index.html"))
            .andExpect(header().string("X-Frame-Options", "DENY"))
            .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-0.01", "5.01", "3.333", "1E+999999999", "1E-999999999", "\"abc\"", "null", "[]"})
    void lasNotasInvalidasSeRechazan(String valor) throws Exception {
        Curso curso = curso();
        Long evaluacion = evaluacion(curso, "Parcial", 100, false);
        pedir(json(post(MI_ESPACIO + "/docente/calificaciones"),
            "{\"matriculaId\":%d,\"evaluacionId\":%d,\"nota\":%s}".formatted(curso.matricula(), evaluacion, valor)),
            sesion(curso.docente(), CLAVE)).andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/estudiantes?tamano=100000", "/estudiantes?tamano=-1", "/estudiantes?pagina=-1",
        "/estudiantes?programaId=abc", "/docentes/abc",
        "/grupos?tamano=100000", "/reportes/boletines/estudiantes/1"})
    void lasConsultasMalEscritasNoTumbanElServicio(String ruta) throws Exception {
        pedir(get(java.net.URI.create("/api/v1" + ruta)), sesion(usuario("ADMIN"), CLAVE))
            .andExpect(status().is4xxClientError());
    }

    @Test
    void unCaracterNuloEnLosDatosSeRechaza() throws Exception {
        pedir(json(post("/api/v1/estudiantes"), """
            {"nombres":"An\\u0000a","apellidos":"Prueba","correo":"nulo%s@example.test","documento":"N%s",
             "codigo":"N%s","programaId":%d}""".formatted(unico, unico, unico,
            jdbc.queryForObject("SELECT MIN(id) FROM programas", Long.class))), sesion(usuario("ADMIN"), CLAVE))
            .andExpect(status().is4xxClientError());
    }
}
