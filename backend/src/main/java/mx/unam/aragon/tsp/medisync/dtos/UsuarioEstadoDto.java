package mx.unam.aragon.tsp.medisync.dtos;

import jakarta.validation.constraints.NotNull;

public record UsuarioEstadoDto(@NotNull(message = "Indica si la cuenta estará activa") Boolean activo) {}
