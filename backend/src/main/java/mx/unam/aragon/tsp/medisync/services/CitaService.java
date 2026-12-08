package mx.unam.aragon.tsp.medisync.services;

import mx.unam.aragon.tsp.medisync.models.Cita;
import mx.unam.aragon.tsp.medisync.models.EstadoCita;
import mx.unam.aragon.tsp.medisync.models.Medico;
import mx.unam.aragon.tsp.medisync.models.Paciente;
import mx.unam.aragon.tsp.medisync.repositories.CitaRepository;
import mx.unam.aragon.tsp.medisync.repositories.MedicoRepository;
import mx.unam.aragon.tsp.medisync.repositories.PacienteRepository;
import org.springframework.dao.DataAccessException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
public class CitaService {

    private final CitaRepository citaRepository;
    private final MongoTemplate mongoTemplate;
    private final CorreoService correoService;
    private final MedicoRepository medicoRepository;
    private final PacienteRepository pacienteRepository;

    public CitaService(CitaRepository citaRepository, CorreoService correoService,
                       MedicoRepository medicoRepository, PacienteRepository pacienteRepository,
                       MongoTemplate mongoTemplate) {
        this.citaRepository = citaRepository;
        this.mongoTemplate = mongoTemplate;
        this.correoService = correoService;
        this.medicoRepository = medicoRepository;
        this.pacienteRepository = pacienteRepository;
    }

    // Registrar una nueva cita y enviar correo de confirmación
    public Cita crearCita(Cita cita) {
        pacienteRepository.findByIdAndActivoTrue(cita.getPacienteId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "El paciente no existe o está suspendido"));

        medicoRepository.findByIdAndActivoTrue(cita.getMedicoId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "El médico no existe o está suspendido"));

        if (citaRepository.existsByMedicoIdAndFechaHoraAndEstadoNot(
                cita.getMedicoId(), cita.getFechaHora(), EstadoCita.CANCELADA)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "El médico ya tiene una cita en esa fecha y hora");
        }

        Cita nuevaCita = citaRepository.save(cita);

        try {
            Optional<Paciente> paciente = pacienteRepository.findByIdAndActivoTrue(nuevaCita.getPacienteId());
            if (paciente.isEmpty()) {
                System.err.println("Advertencia: No se envió la confirmación porque no se encontró un paciente activo.");
            } else {
                String correo = paciente.get().getCorreo();
                if (correo == null || correo.isBlank()) {
                    System.err.println("Advertencia: No se envió la confirmación porque el paciente no tiene correo.");
                } else {
                    correoService.enviarCorreoConfirmacion(correo.trim(), nuevaCita.getFechaHora().toString());
                }
            }
        } catch (RuntimeException e) {
            System.err.println("Advertencia: No se pudo enviar el correo de confirmación: " + e.getMessage());
        }

        return nuevaCita;
    }

    // Consultar todas las citas registradas
    public List<Cita> obtenerTodasLasCitas() {
        return citaRepository.findAll();
    }

    public List<Cita> obtenerCitasDeMedico(String usuarioId) {
        Medico medico = obtenerMedicoAsociado(usuarioId);
        return citaRepository.findByMedicoId(medico.getId());
    }

    // Consultar una cita específica por su ID
    public Optional<Cita> obtenerCitaPorId(String id) {
        return citaRepository.findById(id);
    }

    public Optional<Cita> obtenerCitaPorIdParaMedico(String id, String usuarioId) {
        Medico medico = obtenerMedicoAsociado(usuarioId);
        Optional<Cita> cita = citaRepository.findById(id);

        if (cita.isPresent() && !Objects.equals(cita.get().getMedicoId(), medico.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes acceso a esta cita");
        }

        return cita;
    }

    private Medico obtenerMedicoAsociado(String usuarioId) {
        return medicoRepository.findByUsuarioId(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "El usuario MEDICO no tiene un perfil de médico asociado"));
    }

    public void cancelarCitasFuturasDeMedico(String medicoId) {
        cancelarCitasFuturas(Criteria.where("medicoId").is(medicoId));
    }

    public void cancelarCitasFuturasDePaciente(String pacienteId) {
        cancelarCitasFuturas(Criteria.where("pacienteId").is(pacienteId));
    }

    private void cancelarCitasFuturas(Criteria titular) {
        Query filtro = Query.query(titular
                .and("estado").is(EstadoCita.PROGRAMADA)
                .and("fechaHora").gt(LocalDateTime.now()));
        try {
            mongoTemplate.updateMulti(filtro, Update.update("estado", EstadoCita.CANCELADA), Cita.class);
        } catch (DataAccessException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "El registro se suspendió, pero no se pudo confirmar la cancelación de todas sus citas futuras",
                    e);
        }
    }

    public Cita cancelarCita(String id) {
        Cita cita = citaRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Cita no encontrada con el ID: " + id));
        if (cita.getEstado() != EstadoCita.CANCELADA) {
            cita.setEstado(EstadoCita.CANCELADA);
            return citaRepository.save(cita);
        } else {
            return cita;
        }
    }
}