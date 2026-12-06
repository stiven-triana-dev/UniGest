package com.unigest.grupo;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;

import org.springframework.data.domain.Page;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/grupos")
@Validated
public class GrupoController {

    private final GrupoService servicio;

    public GrupoController(GrupoService servicio) {
        this.servicio = servicio;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Page<GrupoResponse> listar(
            @RequestParam(defaultValue = "") String buscar,
            @RequestParam(required = false) @Positive Long periodoId,
            @RequestParam(defaultValue = "") String estado,
            @RequestParam(defaultValue = "0") @Min(0) int pagina,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int tamano) {
        return servicio.listar(buscar, periodoId, estado, pagina, tamano);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public GrupoResponse consultar(@PathVariable Long id) {
        return servicio.consultar(id);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<GrupoResponse> crear(
            @Valid @RequestBody GrupoRequest solicitud) {

        GrupoResponse creado = servicio.crear(solicitud);

        return ResponseEntity
                .created(URI.create("/api/v1/grupos/" + creado.id()))
                .body(creado);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public GrupoResponse actualizar(
            @PathVariable Long id,
            @Valid @RequestBody GrupoRequest solicitud) {

        return servicio.actualizar(id, solicitud);
    }

    @PatchMapping("/{id}/estado")
    @PreAuthorize("hasRole('ADMIN')")
    public GrupoResponse cambiarEstado(
            @PathVariable Long id,
            @RequestBody Map<String, String> solicitud) {

        String estado = solicitud.get("estado");

        if (estado == null || estado.isBlank()) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El estado es obligatorio");
        }

        return servicio.cambiarEstado(id, estado);
    }
}
