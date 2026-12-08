package mx.unam.aragon.tsp.medisync.dtos;

import java.time.LocalDateTime;
import java.util.List;

import mx.unam.aragon.tsp.medisync.models.HorarioLaboral;

public record DisponibilidadCitaDTO(
        boolean horariosConfigurados,
        List<HorarioLaboral> jornada,
        List<Opcion> horarios) {

    public record Opcion(LocalDateTime inicio, LocalDateTime fin, boolean disponible, String motivo) {}
}
