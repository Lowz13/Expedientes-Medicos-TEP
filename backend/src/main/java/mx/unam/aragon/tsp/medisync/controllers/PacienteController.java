package mx.unam.aragon.tsp.medisync.controllers;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import jakarta.validation.Valid;
import mx.unam.aragon.tsp.medisync.dtos.PacienteDatosClinicosDTO;
import mx.unam.aragon.tsp.medisync.dtos.PacienteRequestDTO;
import mx.unam.aragon.tsp.medisync.dtos.PacienteResponseDTO;
import mx.unam.aragon.tsp.medisync.services.PacienteService;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/pacientes")
public class PacienteController {
    private final PacienteService pacienteService;

    public PacienteController(PacienteService pacienteService) {
        this.pacienteService = pacienteService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPCIONISTA')")
    public ResponseEntity<PacienteResponseDTO> crearPaciente(@Valid @RequestBody PacienteRequestDTO request) {
        PacienteResponseDTO creado = pacienteService.crearPaciente(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(creado);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPCIONISTA', 'MEDICO')")
    public ResponseEntity<List<PacienteResponseDTO>> listarPacientes(
            @RequestParam(required = false) String busqueda) {
        return ResponseEntity.ok(pacienteService.listarPacientes(busqueda));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPCIONISTA', 'MEDICO')")
    public ResponseEntity<PacienteResponseDTO> obtenerPacientePorId(@PathVariable String id) {
        return ResponseEntity.ok(pacienteService.buscarPacientePorId(id));
    }

    @GetMapping("/{id}/datos-clinicos")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEDICO')")
    public ResponseEntity<PacienteDatosClinicosDTO> obtenerDatosClinicos(@PathVariable String id) {
        return ResponseEntity.ok(pacienteService.buscarDatosClinicos(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPCIONISTA')")
    public ResponseEntity<PacienteResponseDTO> actualizarPaciente(
            @PathVariable String id,
            @Valid @RequestBody PacienteRequestDTO request) {
        return ResponseEntity.ok(pacienteService.actualizarPaciente(id, request));
    }

    @GetMapping("/todos")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEDICO')")
    public ResponseEntity<List<PacienteResponseDTO>> listarTodosPacientes() {
        return ResponseEntity.ok(
                pacienteService.listarTodosPacientes());
    }

    @PatchMapping("/{id}/estado")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PacienteResponseDTO> cambiarEstadoPaciente(
            @PathVariable String id,
            @RequestParam boolean activo) {

        return ResponseEntity.ok(
                pacienteService.cambiarEstadoPaciente(id, activo));
    }
}