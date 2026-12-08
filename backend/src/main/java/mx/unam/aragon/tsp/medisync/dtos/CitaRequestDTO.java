package mx.unam.aragon.tsp.medisync.dtos;

import java.time.LocalDateTime;

import mx.unam.aragon.tsp.medisync.models.Cita;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class CitaRequestDTO {
    public String pacienteId;
    public String medicoId;
    public LocalDateTime fechaHora;
    public String motivo;
    public Object duracionMinutos = Cita.DURACION_PREDETERMINADA;

    public Cita aCita() {
        if (!(duracionMinutos instanceof Integer minutos) || !Cita.duracionValida(minutos)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La duración debe ser de 15, 30, 45 o 60 minutos");
        }
        Cita cita = new Cita();
        cita.setPacienteId(pacienteId);
        cita.setMedicoId(medicoId);
        cita.setFechaHora(fechaHora);
        cita.setMotivo(motivo);
        cita.setDuracionMinutos(minutos);
        return cita;
    }
}
