package mx.unam.aragon.tsp.medisync.services;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import mx.unam.aragon.tsp.medisync.models.Cita;
import mx.unam.aragon.tsp.medisync.models.Consulta;
import mx.unam.aragon.tsp.medisync.models.EstadoCita;
import mx.unam.aragon.tsp.medisync.models.Medico;
import mx.unam.aragon.tsp.medisync.repositories.ConsultaRepository;
import mx.unam.aragon.tsp.medisync.repositories.MedicoRepository;
import mx.unam.aragon.tsp.medisync.repositories.PacienteRepository;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class ConsultaService {

    private final ConsultaRepository consultaRepository;
    private final MedicoRepository medicoRepository;
    private final PacienteRepository pacienteRepository;
    private final CitaService citaService;

    public ConsultaService(
            ConsultaRepository consultaRepository,
            MedicoRepository medicoRepository,
            PacienteRepository pacienteRepository,
            CitaService citaService) {

        this.consultaRepository = consultaRepository;
        this.medicoRepository = medicoRepository;
        this.pacienteRepository = pacienteRepository;
        this.citaService = citaService;
    }

    public Consulta crearConsulta(Consulta consulta, String usuarioId) {
        validarDatos(consulta);

        // Comparte el monitor con el alta y cancelación de citas y con las suspensiones.
        synchronized (citaService) {
            Medico medico = obtenerMedicoActivo(usuarioId);

            String citaId = consulta.getCitaId();
            Cita cita = citaId == null ? null : validarCita(citaId, consulta.getPacienteId(), medico.getId());

            pacienteRepository.findByIdAndActivoTrue(consulta.getPacienteId())
                    .orElseThrow(() -> new ResponseStatusException(
                            cita == null ? HttpStatus.NOT_FOUND : HttpStatus.BAD_REQUEST, "Paciente no encontrado o suspendido"));

            consulta.setId(null);
            consulta.setMedicoId(medico.getId());
            consulta.setFechaConsulta(LocalDateTime.now());
            consulta.setDiagnostico(consulta.getDiagnostico().trim());
            consulta.setTratamiento(consulta.getTratamiento().trim());
            if (consulta.getNotasMedicas() != null) consulta.setNotasMedicas(consulta.getNotasMedicas().trim());

            return cita == null ? consultaRepository.save(consulta) : guardarConsultaVinculada(consulta, cita);
        }
    }

    public void recuperarCierre(String citaId, String usuarioId) {
        synchronized (citaService) {
            Medico medico = obtenerMedicoActivo(usuarioId);
            Cita cita = citaService.obtenerCitaPorId(citaId).orElseThrow(() ->
                    new ResponseStatusException(HttpStatus.NOT_FOUND, "Cita no encontrada"));
            if (!medico.getId().equals(cita.getMedicoId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La cita pertenece a otro médico");
            }
            if (cita.getEstado() == EstadoCita.CANCELADA) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "La cita está cancelada");
            }

            Consulta guardada = consultaRepository.findByCitaId(citaId).orElseThrow(() ->
                    new ResponseStatusException(HttpStatus.NOT_FOUND, "La cita no tiene una consulta registrada"));
            if (!medico.getId().equals(guardada.getMedicoId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La consulta pertenece a otro médico");
            }
            if (cita.getPacienteId() == null || !cita.getPacienteId().equals(guardada.getPacienteId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "El paciente no coincide con la consulta registrada");
            }
            if (cita.getEstado() == EstadoCita.ATENDIDA) return;
            validarCitaProgramada(cita);
            pacienteRepository.findByIdAndActivoTrue(cita.getPacienteId()).orElseThrow(() ->
                    new ResponseStatusException(HttpStatus.BAD_REQUEST, "Paciente no encontrado o suspendido"));
            cerrarCitaGuardada(cita);
        }
    }

    private Medico obtenerMedicoActivo(String usuarioId) {
        return medicoRepository.findByUsuarioId(usuarioId)
                .filter(Medico::isActivo)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "No existe un perfil médico activo asociado a la sesión"));
    }

    private void validarDatos(Consulta consulta) {
        if (consulta.getPacienteId() == null || consulta.getPacienteId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Debe seleccionar un paciente");
        }
        if (consulta.getCitaId() != null && consulta.getCitaId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El ID de la cita no puede estar vacío");
        }
        if (consulta.getDiagnostico() == null || consulta.getDiagnostico().isBlank()
                || consulta.getTratamiento() == null || consulta.getTratamiento().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El diagnóstico y el tratamiento son obligatorios");
        }
    }

    private Cita validarCita(String citaId, String pacienteId, String medicoId) {
        Cita cita = citaService.obtenerCitaPorId(citaId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Cita no encontrada"));
        if (!medicoId.equals(cita.getMedicoId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "La cita pertenece a otro médico");
        }
        if (!pacienteId.equals(cita.getPacienteId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El paciente no corresponde a la cita");
        }
        validarCitaProgramada(cita);
        return cita;
    }

    private void validarCitaProgramada(Cita cita) {
        if (cita.getEstado() != EstadoCita.PROGRAMADA) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La cita ya fue cancelada o atendida");
        }
        if (cita.getFechaHora() == null || cita.getFechaHora().isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La cita todavía no está en horario de atención");
        }
    }

    private Consulta guardarConsultaVinculada(Consulta nueva, Cita cita) {
        Consulta guardada;
        try {
            Optional<Consulta> anterior = consultaRepository.findByCitaId(cita.getId());
            if (anterior.isPresent()) {
                guardada = anterior.get();
                if (!coincideConReintento(guardada, nueva)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Ya hay una consulta vinculada. Puedes recuperar el cierre desde Agenda");
                }
            } else {
                guardada = consultaRepository.save(nueva);
            }
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La cita ya tiene una consulta vinculada", e);
        } catch (DataAccessException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "No se pudo confirmar el registro. Reintenta con los mismos datos", e);
        }

        cerrarCitaGuardada(cita);
        return guardada;
    }

    private void cerrarCitaGuardada(Cita cita) {
        try {
            citaService.marcarAtendida(cita);
        } catch (DataAccessException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "La consulta está guardada. Puedes recuperar el cierre desde Agenda", e);
        }
    }

    private boolean coincideConReintento(Consulta anterior, Consulta nueva) {
        return Objects.equals(anterior.getMedicoId(), nueva.getMedicoId())
                && Objects.equals(anterior.getPacienteId(), nueva.getPacienteId())
                && Objects.equals(anterior.getDiagnostico(), nueva.getDiagnostico())
                && Objects.equals(anterior.getTratamiento(), nueva.getTratamiento())
                && Objects.equals(anterior.getNotasMedicas(), nueva.getNotasMedicas());
    }

    public List<Consulta> obtenerHistorialPorPaciente(String pacienteId) {
        List<Consulta> historial =
                consultaRepository.findByPacienteId(pacienteId);

        for (Consulta consulta : historial) {
            if (consulta.getMedicoId() != null) {
                 medicoRepository.findById(consulta.getMedicoId())
                       .ifPresent(medico -> {
                           String nombreCompleto = Stream.of(
                                   medico.getNombre(),
                                   medico.getApellidoPaterno(),
                                   medico.getApellidoMaterno()
                           )
                           .filter(Objects::nonNull)
                           .filter(nombre -> !nombre.isBlank())
                           .collect(Collectors.joining(" "));

                           consulta.setMedicoNombre(nombreCompleto);
                      });
            }
        }

        return historial;
  }

    public Optional<Consulta> obtenerConsultaPorId(String id) {
        return consultaRepository.findById(id);
    }
}