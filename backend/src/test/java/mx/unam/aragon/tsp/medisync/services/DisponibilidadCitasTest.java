package mx.unam.aragon.tsp.medisync.services;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import mx.unam.aragon.tsp.medisync.dtos.CitaRequestDTO;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.UpdateDefinition;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DisponibilidadCitasTest {

    private final LocalDate lunes = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));

    @Mock private ConsultaRepository consultaRepository;
    @Mock private MongoTemplate mongoTemplate;
    @Mock private CitaRepository citaRepository;
    @Mock private CorreoService correoService;
    @Mock private MedicoRepository medicoRepository;
    @Mock private PacienteRepository pacienteRepository;
    @InjectMocks private CitaService citaService;

    @ParameterizedTest
    @ValueSource(ints = {15, 30, 45, 60})
    void persisteCadaDuracionPermitidaYUnaCitaPuedeTerminarAlFinalDelIntervalo(int duracion) {
        registrarParticipantes(jornadaHabitual());
        simularCitas(List.of());
        when(citaRepository.save(any(Cita.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
        CitaRequestDTO solicitud = new CitaRequestDTO();
        solicitud.medicoId = "medico";
        solicitud.pacienteId = "paciente";
        solicitud.fechaHora = lunes.atTime(12, 0).minusMinutes(duracion);
        solicitud.duracionMinutos = duracion;

        Cita guardada = citaService.crearCita(solicitud.aCita());

        assertEquals(duracion, guardada.getDuracionMinutos());
        assertEquals(lunes.atTime(12, 0), guardada.calcularFin());
    }

    @ParameterizedTest
    @ValueSource(ints = {-15, 0, 16, 61})
    void rechazaDuracionesInvalidasAlGuardarYConsultar(int duracion) {
        CitaRequestDTO solicitud = new CitaRequestDTO();
        solicitud.duracionMinutos = duracion;
        assertEquals(HttpStatus.BAD_REQUEST,
                assertThrows(ResponseStatusException.class, solicitud::aCita).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> citaService.consultarDisponibilidad("medico", "paciente", lunes, duracion)).getStatusCode());
        verifyNoInteractions(citaRepository);
    }

    @Test
    void distingueOmitirDuracionDeEnviarUnValorNuloDecimalOTexto() {
        CitaRequestDTO solicitud = new CitaRequestDTO();
        assertEquals(30, solicitud.aCita().getDuracionMinutos());
        for (Object valor : new Object[]{null, 30.5, "30"}) {
            solicitud.duracionMinutos = valor;
            assertEquals(HttpStatus.BAD_REQUEST,
                    assertThrows(ResponseStatusException.class, solicitud::aCita).getStatusCode());
        }
    }

    @ParameterizedTest
    @CsvSource({"0,7,45,30", "0,11,45,30", "0,12,0,15", "1,10,0,30", "-14,10,0,30"})
    void rechazaFueraDeJornadaEnDescansoEnDiaLibreOEnElPasado(int dias, int hora, int minuto, int duracion) {
        registrarParticipantes(jornadaHabitual());
        Cita cita = cita("medico", "paciente", lunes.plusDays(dias).atTime(hora, minuto), duracion);

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> citaService.crearCita(cita)).getStatusCode());
        verifyNoInteractions(citaRepository);
    }

    @Test
    void rechazaUnMedicoSinHorariosYDevuelveRespuestaVaciaAlConsultar() {
        registrarParticipantes(List.of());
        Cita cita = cita("medico", "paciente", lunes.atTime(9, 0), 30);

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> citaService.crearCita(cita)).getStatusCode());
        var disponibilidad = citaService.consultarDisponibilidad("medico", "paciente", lunes, 30);
        assertFalse(disponibilidad.horariosConfigurados());
        assertTrue(disponibilidad.horarios().isEmpty());
        verifyNoInteractions(citaRepository);
    }

    @ParameterizedTest
    @CsvSource({"9,45,30", "10,0,15", "10,15,30"})
    void rechazaTraslapesParcialesYContenidosConCitaAnteriorSinDuracion(int hora, int minuto, int duracion) {
        registrarParticipantes(jornadaHabitual());
        Cita antigua = cita("medico", "otro-paciente", lunes.atTime(10, 0), null);
        simularCitas(List.of(antigua));

        assertEquals(30, antigua.getDuracionMinutos());
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> citaService.crearCita(cita("medico", "paciente", lunes.atTime(hora, minuto), duracion)))
                .getStatusCode());
    }

    @Test
    void permiteCitasConsecutivasYDistingueParticipantesDistintos() {
        registrarParticipantes(jornadaHabitual());
        simularCitas(List.of(
                cita("medico", "paciente", lunes.atTime(9, 30), 30),
                cita("otro-medico", "otro-paciente", lunes.atTime(10, 0), 30)));
        when(citaRepository.save(any(Cita.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        Cita guardada = citaService.crearCita(cita("medico", "paciente", lunes.atTime(10, 0), 30));
        assertEquals(lunes.atTime(10, 0), guardada.getFechaHora());
    }

    @Test
    void detectarCitaDelMismoPacienteQueCruzaMedianoche() {
        registrarParticipantes(List.of(new HorarioLaboral(HorarioLaboral.Dia.LUNES, "00:00", "02:00")));
        simularCitas(List.of(cita("otro-medico", "paciente", lunes.minusDays(1).atTime(23, 45), 30)));
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> citaService.crearCita(cita("medico", "paciente", lunes.atStartOfDay(), 15))).getStatusCode());

        var disponibilidad = citaService.consultarDisponibilidad("medico", "paciente", lunes, 15);
        assertFalse(disponibilidad.horarios().get(0).disponible());
        assertTrue(disponibilidad.horarios().get(1).disponible());
    }

    @Test
    void disponibilidadReflejaConflictoDelPacienteYPermiteGuardarElHorarioTrasCancelar() {
        registrarParticipantes(jornadaHabitual());
        Cita anterior = cita("otro-medico", "paciente", lunes.atTime(11, 0), 30);
        anterior.setId("anterior");
        List<Cita> citas = new ArrayList<>(List.of(anterior));
        simularCitas(citas);
        when(citaRepository.findById("anterior")).thenReturn(Optional.of(anterior));
        when(mongoTemplate.findAndModify(any(Query.class), any(UpdateDefinition.class), eq(Cita.class)))
                .thenReturn(anterior);
        when(citaRepository.save(any(Cita.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        var disponibilidad = citaService.consultarDisponibilidad("medico", "paciente", lunes, 30);
        assertEquals(2, disponibilidad.jornada().size());
        assertFalse(opcion(disponibilidad, 11, 0).disponible());
        assertTrue(opcion(disponibilidad, 11, 30).disponible());
        assertTrue(disponibilidad.horarios().stream().noneMatch(opcion -> opcion.inicio().getHour() == 12));
        Cita nueva = cita("medico", "paciente", lunes.atTime(11, 0), 30);
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> citaService.crearCita(nueva)).getStatusCode());

        citaService.cancelarCita("anterior");
        var actualizada = citaService.consultarDisponibilidad("medico", "paciente", lunes, 30);
        assertTrue(opcion(actualizada, 11, 0).disponible());
        assertEquals(lunes.atTime(11, 30), citaService.crearCita(nueva).calcularFin());
    }

    @Test
    void disponibilidadMarcaComoNoDisponiblesLasHorasPasadas() {
        registrarParticipantes(jornadaHabitual());
        simularCitas(List.of());

        var disponibilidad = citaService.consultarDisponibilidad("medico", "paciente", lunes.minusWeeks(2), 30);
        assertFalse(disponibilidad.horarios().isEmpty());
        assertTrue(disponibilidad.horarios().stream().noneMatch(DisponibilidadCitaDTO.Opcion::disponible));
    }

    @Test
    void dosAltasSimultaneasDelMismoHorarioSoloGuardanUnaCita() throws Exception {
        registrarParticipantes(jornadaHabitual());
        List<Cita> citas = new ArrayList<>();
        simularCitas(citas);
        when(citaRepository.save(any(Cita.class))).thenAnswer(invocacion -> {
            Cita cita = invocacion.getArgument(0);
            citas.add(cita);
            return cita;
        });

        CountDownLatch inicio = new CountDownLatch(1);
        try (var ejecutor = Executors.newFixedThreadPool(2)) {
            var primera = ejecutor.submit(() -> intentarAgendar(inicio));
            var segunda = ejecutor.submit(() -> intentarAgendar(inicio));
            inicio.countDown();

            assertEquals(List.of(201, 409), List.of(
                    primera.get(5, TimeUnit.SECONDS), segunda.get(5, TimeUnit.SECONDS))
                    .stream().sorted().toList());
            assertEquals(1, citas.size());
        }
    }

    private int intentarAgendar(CountDownLatch inicio) throws InterruptedException {
        inicio.await();
        try {
            citaService.crearCita(cita("medico", "paciente", lunes.atTime(10, 0), 30));
            return 201;
        } catch (ResponseStatusException e) {
            return e.getStatusCode().value();
        }
    }

    private DisponibilidadCitaDTO.Opcion opcion(DisponibilidadCitaDTO disponibilidad, int hora, int minuto) {
        return disponibilidad.horarios().stream()
                .filter(opcion -> opcion.inicio().equals(lunes.atTime(hora, minuto)))
                .findFirst().orElseThrow();
    }

    private List<HorarioLaboral> jornadaHabitual() {
        return List.of(new HorarioLaboral(HorarioLaboral.Dia.LUNES, "08:00", "12:00"),
                new HorarioLaboral(HorarioLaboral.Dia.LUNES, "14:00", "18:00"));
    }

    private void registrarParticipantes(List<HorarioLaboral> horarios) {
        Medico medico = new Medico();
        medico.setHorariosLaborales(horarios);
        when(medicoRepository.findByIdAndActivoTrue("medico")).thenReturn(Optional.of(medico));
        when(pacienteRepository.findByIdAndActivoTrue("paciente")).thenReturn(Optional.of(new Paciente()));
    }

    private void simularCitas(List<Cita> existentes) {
        when(citaRepository.buscarPosiblesTraslapes(anyString(), anyString(), any(), any()))
                .thenAnswer(invocacion -> {
                    String medicoId = invocacion.getArgument(0);
                    String pacienteId = invocacion.getArgument(1);
                    LocalDateTime desde = invocacion.getArgument(2);
                    LocalDateTime hasta = invocacion.getArgument(3);
                    return existentes.stream()
                            .filter(cita -> medicoId.equals(cita.getMedicoId()) || pacienteId.equals(cita.getPacienteId()))
                            .filter(cita -> !cita.getFechaHora().isBefore(desde) && cita.getFechaHora().isBefore(hasta))
                            .filter(cita -> cita.getEstado() != EstadoCita.CANCELADA)
                            .toList();
                });
    }

    private Cita cita(String medico, String paciente, LocalDateTime inicio, Integer minutos) {
        Cita cita = new Cita();
        cita.setMedicoId(medico);
        cita.setPacienteId(paciente);
        cita.setFechaHora(inicio);
        cita.setDuracionMinutos(minutos);
        return cita;
    }
}
