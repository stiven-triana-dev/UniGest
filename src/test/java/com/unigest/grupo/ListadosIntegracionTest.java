package com.unigest.grupo;

import com.unigest.docente.DocenteService;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.Rollback;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
@Rollback
class ListadosIntegracionTest {

    @Autowired private DocenteService docentes;
    @Autowired private GrupoService grupos;
    @Autowired private JdbcTemplate jdbc;

    private String unico;
    private Long periodoId;

    @BeforeEach
    void preparar() {
        unico = UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        periodoId = jdbc.queryForObject("SELECT id FROM periodos ORDER BY id LIMIT 1", Long.class);
        Long asignaturaId = jdbc.queryForObject("SELECT id FROM asignaturas ORDER BY id LIMIT 1", Long.class);

        Long activo = nuevoDocente("Zuleima", true);
        Long inactivo = nuevoDocente("Zuleima", false);

        for (int i = 1; i <= 3; i++) {
            jdbc.update("""
                INSERT INTO grupos (asignatura_id, docente_id, periodo_id, codigo, cupo, estado)
                VALUES (?, ?, ?, ?, 20, ?)
                """, asignaturaId, activo, periodoId, "Q" + unico + i, i == 3 ? "CERRADO" : "ABIERTO");
        }
        jdbc.update("""
            INSERT INTO grupos (asignatura_id, docente_id, periodo_id, codigo, cupo, estado)
            VALUES (?, ?, ?, ?, 20, 'BORRADOR')
            """, asignaturaId, inactivo, periodoId, "Q" + unico + "9");
    }

    private Long nuevoDocente(String nombre, boolean activo) {
        String sufijo = unico + (activo ? "a" : "i");
        Long usuarioId = jdbc.queryForObject("""
            INSERT INTO usuarios (nombres, apellidos, correo, clave_hash, activo)
            VALUES (?, ?, ?, 'HASH_FICTICIO_NO_UTILIZABLE_123456', ?)
            RETURNING id
            """, Long.class, nombre, "Ap" + sufijo, "doc-" + sufijo + "@example.test", activo);
        jdbc.update("""
            INSERT INTO docentes (usuario_id, codigo, documento, fecha_vinculacion)
            VALUES (?, ?, ?, CURRENT_DATE)
            """, usuarioId, "D-" + sufijo, "DOC-" + sufijo);
        return usuarioId;
    }

    @Test
    void buscaDocentesActivosPorApellidoSinDistinguirMayusculas() {
        var pagina = docentes.listar(" AP" + unico.toUpperCase(), 0, 10);

        assertEquals(1, pagina.getTotalElements());
        assertEquals("D-" + unico + "a", pagina.getContent().get(0).codigo());
    }

    @Test
    void buscaGruposPorCodigoYCuentaTodasLasPaginas() {
        var pagina = grupos.listar("q" + unico, null, null, 0, 2);

        assertEquals(4, pagina.getTotalElements());
        assertEquals(2, pagina.getTotalPages());
        assertEquals(2, pagina.getContent().size());
        assertNotNull(pagina.getContent().get(0).docenteNombre());
    }

    @Test
    void filtraGruposPorEstadoYPeriodo() {
        var abiertos = grupos.listar("q" + unico, periodoId, "abierto", 0, 10);
        var cerrados = grupos.listar("q" + unico, periodoId, "CERRADO", 0, 10);

        assertEquals(2, abiertos.getTotalElements());
        assertTrue(abiertos.getContent().stream().allMatch(g -> "ABIERTO".equals(g.estado())));
        assertEquals(1, cerrados.getTotalElements());
    }

    @Test
    void buscaGruposPorNombreDelDocente() {
        var pagina = grupos.listar("ap" + unico + "a", null, "", 0, 10);

        assertEquals(3, pagina.getTotalElements());
    }
}
