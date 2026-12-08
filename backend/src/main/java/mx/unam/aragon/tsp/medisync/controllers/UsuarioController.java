package mx.unam.aragon.tsp.medisync.controllers;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import jakarta.validation.Valid;
import mx.unam.aragon.tsp.medisync.dtos.UsuarioDatosDto;
import mx.unam.aragon.tsp.medisync.dtos.UsuarioEstadoDto;
import mx.unam.aragon.tsp.medisync.dtos.UsuarioPasswordDto;
import mx.unam.aragon.tsp.medisync.dtos.UsuarioRequestDto;
import mx.unam.aragon.tsp.medisync.dtos.UsuarioResponseDto;
import mx.unam.aragon.tsp.medisync.services.UsuarioService;

@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/usuarios")
@PreAuthorize("hasRole('ADMIN')")
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @PostMapping
    public ResponseEntity<UsuarioResponseDto> crearUsuario(@Valid @RequestBody UsuarioRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(usuarioService.crearUsuario(request));
    }

    @GetMapping
    public ResponseEntity<List<UsuarioResponseDto>> listarUsuarios(
            @RequestParam(defaultValue = "false") boolean incluirSuspendidos) {
        return ResponseEntity.ok(usuarioService.listarUsuarios(incluirSuspendidos));
    }

    @GetMapping("/{id}")
    public ResponseEntity<UsuarioResponseDto> consultarUsuario(@PathVariable String id) {
        return ResponseEntity.ok(usuarioService.consultarUsuario(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<UsuarioResponseDto> actualizarUsuario(
            @PathVariable String id, @Valid @RequestBody UsuarioDatosDto request) {
        return ResponseEntity.ok(usuarioService.actualizarUsuario(id, request));
    }

    @PatchMapping("/{id}/estado")
    public ResponseEntity<UsuarioResponseDto> cambiarEstado(@PathVariable String id,
            @Valid @RequestBody UsuarioEstadoDto request, Authentication autenticacion) {
        return ResponseEntity.ok(usuarioService.cambiarEstado(id, request.activo(), autenticacion.getName()));
    }

    @PatchMapping("/{id}/password")
    public ResponseEntity<Void> restablecerPassword(
            @PathVariable String id, @Valid @RequestBody UsuarioPasswordDto request) {
        usuarioService.restablecerPassword(id, request.password());
        return ResponseEntity.noContent().build();
    }
}
