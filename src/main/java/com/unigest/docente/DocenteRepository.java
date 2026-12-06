package com.unigest.docente;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DocenteRepository extends JpaRepository<Docente, Long> {

    boolean existsByCodigo(String codigo);

    boolean existsByDocumento(String documento);

    @Query(value = """
            select d from Docente d join fetch d.usuario u
            where u.activo = true
              and (:texto = '' or lower(u.nombres) like concat('%', :texto, '%')
                   or lower(u.apellidos) like concat('%', :texto, '%')
                   or lower(u.correo) like concat('%', :texto, '%')
                   or lower(d.codigo) like concat('%', :texto, '%')
                   or lower(d.documento) like concat('%', :texto, '%'))
            """,
            countQuery = """
            select count(d) from Docente d join d.usuario u
            where u.activo = true
              and (:texto = '' or lower(u.nombres) like concat('%', :texto, '%')
                   or lower(u.apellidos) like concat('%', :texto, '%')
                   or lower(u.correo) like concat('%', :texto, '%')
                   or lower(d.codigo) like concat('%', :texto, '%')
                   or lower(d.documento) like concat('%', :texto, '%'))
            """)
    Page<Docente> buscarActivos(@Param("texto") String texto, Pageable pageable);
}
