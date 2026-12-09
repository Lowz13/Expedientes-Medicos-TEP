package mx.unam.aragon.tsp.medisync.services;

import mx.unam.aragon.tsp.medisync.dtos.DisponibilidadCitaDTO;
import mx.unam.aragon.tsp.medisync.models.Cita;
import mx.unam.aragon.tsp.medisync.models.EstadoCita;
import mx.unam.aragon.tsp.medisync.models.HorarioLaboral;
import mx.unam.aragon.tsp.medisync.models.Medico;
import mx.unam.aragon.tsp.medisync.models.Paciente;
import mx.unam.aragon.tsp.medisync.repositories.CitaRepository;
import mx.unam.aragon.tsp.medisync.repositories.ConsultaRepository;
import mx.unam.aragon.tsp.medisync.repositories.MedicoRepository;
import mx.unam.aragon.tsp.medisync.repositories.PacienteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

@Service
public class CitaService {

    private static final Logger log = LoggerFactory.getLogger(CitaService.class);

    private final CitaRepository citaRepository;
    private final ConsultaRepository consultaRepository;
    private final MongoTemplate mongoTemplate;
    private final CorreoService correoService;
    private final MedicoRepository medicoRepository;
    private final PacienteRepository pacienteRepository;

    public CitaService(CitaRepository citaRepository, CorreoService correoService,
                       MedicoRepository medicoRepository, PacienteRepository pacienteRepository,
                       MongoTemplate mongoTemplate, ConsultaRepository consultaRepository) {
        this.citaRepository = citaRepository;
        this.consultaRepository = consultaRepository;
        this.mongoTemplate = mongoTemplate;
        this.correoService = correoService;
        this.medicoRepository = medicoRepository;
        this.pacienteRepository = pacienteRepository;
    }

    // Registrar una nueva cita y enviar correo de confirmación
    public Cita crearCita(Cita cita) {
        Cita nuevaCita = guardarCitaDisponible(cita);

        notificar(nuevaCita, false);
        return nuevaCita;
    }

    // Las ediciones de jornada y suspensiones usan este mismo monitor en la instancia local.
    private synchronized Cita guardarCitaDisponible(Cita cita) {
        Medico medico = obtenerParticipantesActivos(cita.getMedicoId(), cita.getPacienteId());
        validarDuracion(cita.getDuracionMinutos());
        LocalDateTime inicio = cita.getFechaHora();
        if (inicio == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica la fecha y hora de la cita");
        }

        LocalDateTime fin = cita.calcularFin();
        List<HorarioLaboral> semana = medico.horariosEfectivos();
        if (semana.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Este médico aún no tiene horarios laborales configurados. Contacta al administrador");
        }
        String motivo = motivoHorario(jornadaPara(semana, inicio.toLocalDate()), inicio, fin, LocalDateTime.now());
        if (motivo != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, motivo);
        }
        if (hayTraslape(buscarPosiblesTraslapes(cita.getMedicoId(), cita.getPacienteId(), inicio, fin), inicio, fin)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El médico o el paciente ya tiene una cita que coincide con ese horario");
        }
        cita.setDuracionMinutos(cita.getDuracionMinutos());
        return citaRepository.save(cita);
    }

    public DisponibilidadCitaDTO consultarDisponibilidad(
            String medicoId, String pacienteId, LocalDate fecha, int duracionMinutos) {
        validarDuracion(duracionMinutos);
        Medico medico = obtenerParticipantesActivos(medicoId, pacienteId);
        List<HorarioLaboral> semana = medico.horariosEfectivos();
        List<HorarioLaboral> jornada = jornadaPara(semana, fecha);
        if (jornada.isEmpty()) {
            return new DisponibilidadCitaDTO(!semana.isEmpty(), jornada, List.of());
        }

        LocalDateTime comienzoDelDia = fecha.atStartOfDay();
        List<Cita> citas = buscarPosiblesTraslapes(
                medicoId, pacienteId, comienzoDelDia, comienzoDelDia.plusDays(1));
        LocalDateTime ahora = LocalDateTime.now();
        List<DisponibilidadCitaDTO.Opcion> opciones = new ArrayList<>();
        for (HorarioLaboral intervalo : jornada) {
            LocalDateTime limite = fecha.atTime(LocalTime.parse(intervalo.horaFin()));
            for (LocalDateTime inicio = fecha.atTime(LocalTime.parse(intervalo.horaInicio()));
                    !inicio.plusMinutes(duracionMinutos).isAfter(limite); inicio = inicio.plusMinutes(15)) {
                LocalDateTime fin = inicio.plusMinutes(duracionMinutos);
                String motivo = motivoHorario(jornada, inicio, fin, ahora);
                if (motivo == null && hayTraslape(citas, inicio, fin)) {
                    motivo = "Horario ocupado";
                }
                opciones.add(new DisponibilidadCitaDTO.Opcion(inicio, fin, motivo == null, motivo));
            }
        }
        return new DisponibilidadCitaDTO(true, jornada, opciones);
    }

    private Medico obtenerParticipantesActivos(String medicoId, String pacienteId) {
        if (pacienteId == null || pacienteId.isBlank() || medicoId == null || medicoId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selecciona un médico y un paciente");
        }
        pacienteRepository.findByIdAndActivoTrue(pacienteId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "El paciente no existe o está suspendido"));
        return medicoRepository.findByIdAndActivoTrue(medicoId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "El médico no existe o está suspendido"));
    }

    private static void validarDuracion(int duracionMinutos) {
        if (!Cita.duracionValida(duracionMinutos)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La duración debe ser de 15, 30, 45 o 60 minutos");
        }
    }

    private static List<HorarioLaboral> jornadaPara(List<HorarioLaboral> semana, LocalDate fecha) {
        return semana.stream()
                .filter(intervalo -> intervalo.dia() == HorarioLaboral.Dia.de(fecha.getDayOfWeek()))
                .toList();
    }

    private static String motivoHorario(
            List<HorarioLaboral> jornada, LocalDateTime inicio, LocalDateTime fin, LocalDateTime ahora) {
        if (inicio.isBefore(ahora)) return "La hora de inicio ya pasó";
        if (jornada.isEmpty()) return "El médico no tiene horario laboral para la fecha seleccionada";
        if (!HorarioLaboral.contiene(jornada, inicio, fin)) {
            return "La cita completa debe quedar dentro de un intervalo laboral del médico";
        }
        return null;
    }

    private List<Cita> buscarPosiblesTraslapes(
            String medicoId, String pacienteId, LocalDateTime inicio, LocalDateTime fin) {
        return citaRepository.buscarPosiblesTraslapes(
                medicoId, pacienteId, inicio.minusMinutes(Cita.DURACION_MAXIMA), fin);
    }

    private static boolean hayTraslape(List<Cita> citas, LocalDateTime inicio, LocalDateTime fin) {
        return citas.stream().anyMatch(cita -> cita.getEstado() != EstadoCita.CANCELADA
                && inicio.isBefore(cita.calcularFin()) && fin.isAfter(cita.getFechaHora()));
    }

    public void verificarCambioDeHorario(String medicoId, List<HorarioLaboral> horarios) {
        boolean hayCitasIncompatibles = citaRepository.findByMedicoIdAndEstadoAndFechaHoraAfter(
                        medicoId, EstadoCita.PROGRAMADA, LocalDateTime.now()).stream()
                .anyMatch(cita -> !HorarioLaboral.contiene(horarios, cita.getFechaHora(), cita.calcularFin()));
        if (hayCitasIncompatibles) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Hay citas futuras incompatibles con el nuevo horario. Gestiona esas citas antes de cambiarlo");
        }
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

        cita.filter(item -> item.getEstado() == EstadoCita.PROGRAMADA).ifPresent(item ->
                item.setCierrePendiente(consultaRepository.existsByCitaId(item.getId())));
        return cita;
    }

    private Medico obtenerMedicoAsociado(String usuarioId) {
        return medicoRepository.findByUsuarioId(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "El usuario MEDICO no tiene un perfil de médico asociado"));
    }

    <T> T conNotificacionesDeCancelacion(Function<List<Cita>, T> operacion) {
        List<Cita> canceladas = new ArrayList<>();
        try {
            synchronized (this) {
                return operacion.apply(canceladas);
            }
        } finally {
            canceladas.forEach(cita -> notificar(cita, true));
        }
    }

    void cancelarCitasFuturasDeMedico(String medicoId, List<Cita> canceladas) {
        cancelarCitasFuturas(Criteria.where("medicoId").is(medicoId), canceladas);
    }

    void cancelarCitasFuturasDePaciente(String pacienteId, List<Cita> canceladas) {
        cancelarCitasFuturas(Criteria.where("pacienteId").is(pacienteId), canceladas);
    }

    private void cancelarCitasFuturas(Criteria titular, List<Cita> canceladas) {
        Query filtro = Query.query(titular
                .and("estado").is(EstadoCita.PROGRAMADA)
                .and("fechaHora").gt(LocalDateTime.now()));
        Query consultaIds = Query.of(filtro);
        consultaIds.fields().include("id");

        try {
            for (Cita candidata : mongoTemplate.find(consultaIds, Cita.class)) {
                Query cambio = Query.of(filtro).addCriteria(Criteria.where("id").is(candidata.getId()));
                Cita confirmada = marcarCancelada(cambio);
                if (confirmada != null) {
                    confirmada.setEstado(EstadoCita.CANCELADA);
                    canceladas.add(confirmada);
                }
            }
        } catch (DataAccessException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "El registro se suspendió, pero no se pudo confirmar la cancelación de todas sus citas futuras",
                    e);
        }
    }

    public Cita cancelarCita(String id) {
        return conNotificacionesDeCancelacion(canceladas -> {
            Cita actual = buscarCita(id);
            if (actual.getEstado() == EstadoCita.CANCELADA) return actual;
            if (actual.getEstado() != EstadoCita.PROGRAMADA) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Solo las citas programadas pueden cancelarse");
            }
            if (consultaRepository.existsByCitaId(id)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "La cita tiene una consulta registrada y no puede cancelarse");
            }

            Cita anterior = marcarCancelada(Query.query(Criteria.where("id").is(id)
                    .and("estado").is(EstadoCita.PROGRAMADA)));
            if (anterior == null) {
                Cita vigente = buscarCita(id);
                if (vigente.getEstado() == EstadoCita.CANCELADA) return vigente;
                throw new ResponseStatusException(HttpStatus.CONFLICT, "La cita cambió de estado y no pudo cancelarse");
            }

            anterior.setEstado(EstadoCita.CANCELADA);
            canceladas.add(anterior);
            return anterior;
        });
    }

    private Cita buscarCita(String id) {
        return obtenerCitaPorId(id).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Cita no encontrada"));
    }

    void marcarAtendida(Cita cita) {
        Query filtro = Query.query(Criteria.where("id").is(cita.getId())
                .and("estado").is(EstadoCita.PROGRAMADA)
                .and("medicoId").is(cita.getMedicoId())
                .and("pacienteId").is(cita.getPacienteId()));
        var resultado = mongoTemplate.updateFirst(filtro, Update.update("estado", EstadoCita.ATENDIDA), Cita.class);
        if (!resultado.wasAcknowledged()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "La consulta está guardada. Puedes recuperar el cierre desde Agenda");
        }
        if (resultado.getMatchedCount() == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La consulta está guardada, pero la cita cambió de estado");
        }
    }

    private Cita marcarCancelada(Query cambio) {
        // findAndModify devuelve el documento anterior únicamente si la escritura encontró una coincidencia.
        return mongoTemplate.findAndModify(cambio, Update.update("estado", EstadoCita.CANCELADA), Cita.class);
    }

    private void notificar(Cita cita, boolean cancelada) {
        try {
            Optional<Paciente> paciente = pacienteRepository.findById(cita.getPacienteId());
            if (paciente.isEmpty() || paciente.get().getCorreo() == null || paciente.get().getCorreo().isBlank()) return;

            Optional<Medico> medico = medicoRepository.findById(cita.getMedicoId());
            if (medico.isEmpty()) return;

            if (cancelada) {
                correoService.enviarCorreoCancelacion(paciente.get(), medico.get(), cita);
            } else {
                correoService.enviarCorreoConfirmacion(paciente.get(), medico.get(), cita);
            }
        } catch (RuntimeException e) {
            // Las excepciones de SMTP pueden contener destinatarios y respuestas del servidor.
            log.warn("No se pudo enviar una notificación de cita ({})", e.getClass().getSimpleName());
        }
    }
}
