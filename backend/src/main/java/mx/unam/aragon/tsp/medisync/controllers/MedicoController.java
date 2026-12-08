package mx.unam.aragon.tsp.medisync.controllers;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import jakarta.validation.Valid;
import mx.unam.aragon.tsp.medisync.dtos.MedicoRequestDTO;
import mx.unam.aragon.tsp.medisync.dtos.MedicoResponseDTO;
import mx.unam.aragon.tsp.medisync.services.MedicoService;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/medicos")
public class MedicoController {

    private final MedicoService medicoService;

    public MedicoController(MedicoService medicoService) {
        this.medicoService = medicoService;
    }

    /**
     * Solo los administradores pueden crear médicos.
     */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<MedicoResponseDTO> crearMedico(@Valid @RequestBody MedicoRequestDTO request) {
        MedicoResponseDTO creado = medicoService.crearMedico(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(creado);
    }

    @GetMapping
    @PreAuthorize ("hasAnyRole('ADMIN', 'RECEPCIONISTA')")
    public ResponseEntity<List<MedicoResponseDTO>> listarMedicos(
            @RequestParam(required = false) String especialidad) {
        return ResponseEntity.ok(medicoService.listarMedicos(especialidad));
    }

    @GetMapping("/{id}")
    @PreAuthorize ("hasAnyRole('ADMIN', 'RECEPCIONISTA')")
    public ResponseEntity<MedicoResponseDTO> obtenerMedicoPorId(@PathVariable String id) {
        return ResponseEntity.ok(medicoService.buscarMedicoPorId(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<MedicoResponseDTO> actualizarMedico(
            @PathVariable String id,
            @Valid @RequestBody MedicoRequestDTO request) {
        return ResponseEntity.ok(medicoService.actualizarMedico(id, request));
    }

    @GetMapping("/todos")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<MedicoResponseDTO>> listarTodosMedicos() {
         return ResponseEntity.ok(
                medicoService.listarTodosMedicos());
    }

    @PatchMapping("/{id}/estado")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<MedicoResponseDTO> cambiarEstadoMedico(
            @PathVariable String id,
            @RequestParam boolean activo) {

         return ResponseEntity.ok(
                 medicoService.cambiarEstadoMedico(id, activo));
    }
}