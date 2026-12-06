package com.unigest.grupo;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface GrupoRepository extends JpaRepository<Grupo, Long> {

    @Override
    @EntityGraph(attributePaths = {
        "asignatura",
        "docente",
        "docente.usuario",
        "periodo"
    })
    List<Grupo> findAll();

    @Override
    @EntityGraph(attributePaths = {
        "asignatura",
        "docente",
        "docente.usuario",
        "periodo"
    })
    Optional<Grupo> findById(Long id);

    boolean existsByPeriodoIdAndAsignaturaIdAndCodigo(
        Long periodoId,
        Long asignaturaId,
        String codigo
    );

    boolean existsByPeriodoIdAndAsignaturaIdAndCodigoAndIdNot(
        Long periodoId,
        Long asignaturaId,
        String codigo,
        Long id
    );

    List<Grupo> findByPeriodoId(Long periodoId);

    List<Grupo> findByDocenteId(Long docenteId);

    @Query(value = """
            select g from Grupo g
            join fetch g.asignatura a
            join fetch g.periodo p
            join fetch g.docente d
            join fetch d.usuario u
            where (:periodoId is null or p.id = :periodoId)
              and (:estado = '' or g.estado = :estado)
              and (:texto = '' or lower(g.codigo) like concat('%', :texto, '%')
                   or lower(a.nombre) like concat('%', :texto, '%')
                   or lower(a.codigo) like concat('%', :texto, '%')
                   or lower(u.nombres) like concat('%', :texto, '%')
                   or lower(u.apellidos) like concat('%', :texto, '%'))
            """,
            countQuery = """
            select count(g) from Grupo g
            join g.asignatura a
            join g.periodo p
            join g.docente d
            join d.usuario u
            where (:periodoId is null or p.id = :periodoId)
              and (:estado = '' or g.estado = :estado)
              and (:texto = '' or lower(g.codigo) like concat('%', :texto, '%')
                   or lower(a.nombre) like concat('%', :texto, '%')
                   or lower(a.codigo) like concat('%', :texto, '%')
                   or lower(u.nombres) like concat('%', :texto, '%')
                   or lower(u.apellidos) like concat('%', :texto, '%'))
            """)
    Page<Grupo> buscar(
        @Param("texto") String texto,
        @Param("periodoId") Long periodoId,
        @Param("estado") String estado,
        Pageable pageable
    );
}
