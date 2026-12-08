package mx.unam.aragon.tsp.medisync.controllers;

import mx.unam.aragon.tsp.medisync.dtos.CitaRequestDTO;
import mx.unam.aragon.tsp.medisync.dtos.DisponibilidadCitaDTO;
import mx.unam.aragon.tsp.medisync.models.Cita;
import org.springframework.format.annotation.DateTimeFormat;
import mx.unam.aragon.tsp.medisync.services.CitaService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/citas") // Ruta base para todas las peticiones de este controlador
public class CitaController {

    private final CitaService citaService;

    public CitaController(CitaService citaService) {
        this.citaService = citaService;
    }

    // POST: Registrar una nueva cita
    // Solo ADMIN y RECEPCIONISTA pueden registrar citas
    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPCIONISTA')")
    public ResponseEntity<Cita> crearCita(@RequestBody CitaRequestDTO solicitud) {
        Cita nuevaCita = citaService.crearCita(solicitud.aCita());
        return new ResponseEntity<>(nuevaCita, HttpStatus.CREATED);
    }

    // GET: Consultar todas las citas
    // Accesible para ADMIN, RECEPCIONISTA y MEDICO
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPCIONISTA', 'MEDICO')")
    public ResponseEntity<List<Cita>> listarCitas(Authentication authentication) {
        List<Cita> citas = esMedico(authentication)
                ? citaService.obtenerCitasDeMedico(authentication.getName())
                : citaService.obtenerTodasLasCitas();
        return ResponseEntity.ok(citas);
    }

    @GetMapping("/disponibilidad")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPCIONISTA')")
    public ResponseEntity<DisponibilidadCitaDTO> consultarDisponibilidad(
            @RequestParam String medicoId,
            @RequestParam String pacienteId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam(defaultValue = "30") int duracionMinutos) {
        return ResponseEntity.ok(citaService.consultarDisponibilidad(
                medicoId, pacienteId, fecha, duracionMinutos));
    }

    // GET: Consultar una cita por ID
    // Accesible para ADMIN, RECEPCIONISTA y MEDICO
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPCIONISTA', 'MEDICO')")
    public ResponseEntity<Cita> obtenerCitaPorId(@PathVariable String id, Authentication authentication) {
        return (esMedico(authentication)
                ? citaService.obtenerCitaPorIdParaMedico(id, authentication.getName())
                : citaService.obtenerCitaPorId(id))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    private boolean esMedico(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_MEDICO".equals(authority.getAuthority()));
    }

    // PATCH: Cancelar una cita por ID
    // Solo ADMIN y RECEPCIONISTA pueden cancelar citas
    @PatchMapping("/{id}/cancelar")
    @PreAuthorize("hasAnyRole('ADMIN', 'RECEPCIONISTA')")
    public ResponseEntity<Cita> cancelarCita(@PathVariable String id) {
        Cita citaCancelada = citaService.cancelarCita(id);
        return ResponseEntity.ok(citaCancelada);
    }
}