package mx.unam.aragon.tsp.medisync.services;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;

import mx.unam.aragon.tsp.medisync.models.Cita;
import mx.unam.aragon.tsp.medisync.models.EstadoCita;
import mx.unam.aragon.tsp.medisync.models.HorarioLaboral;
import mx.unam.aragon.tsp.medisync.models.Medico;
import mx.unam.aragon.tsp.medisync.models.Paciente;
import mx.unam.aragon.tsp.medisync.repositories.CitaRepository;
import mx.unam.aragon.tsp.medisync.repositories.ConsultaRepository;
import mx.unam.aragon.tsp.medisync.repositories.MedicoRepository;
import mx.unam.aragon.tsp.medisync.repositories.PacienteRepository;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.UpdateDefinition;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.times;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CitaServiceTest {

    @Mock
    private CitaRepository citaRepository;

    @Mock
    private ConsultaRepository consultaRepository;

    @Mock
    private MongoTemplate mongoTemplate;

    @Mock
    private CorreoService correoService;

    @Mock
    private MedicoRepository medicoRepository;

    @Mock
    private PacienteRepository pacienteRepository;

    @InjectMocks
    private CitaService citaService;

    @Test
    void rechazaCrearCitaSiElRepositorioDetectaUnaCitaNoCanceladaEnElMismoHorario() {
        Cita cita = cita("paciente-123", "medico-123", EstadoCita.PROGRAMADA);
        configurarPacienteActivo(cita, new Paciente());
        configurarMedicoActivo(cita);
        Cita existente = cita("otro-paciente", "medico-123", EstadoCita.PROGRAMADA);
        when(citaRepository.buscarPosiblesTraslapes("medico-123", "paciente-123",
                cita.getFechaHora().minusMinutes(Cita.DURACION_MAXIMA), cita.calcularFin()))
                .thenReturn(List.of(existente));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> citaService.crearCita(cita));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(citaRepository, never()).save(cita);
    }

    @Test
    void notificaAlCorreoDelPacienteDespuesDeGuardar() {
        Cita cita = configurarAltaSinConflicto();
        Paciente paciente = pacienteConCorreo(cita, "paciente@example.com");
        Medico medico = medico(cita.getMedicoId());
        when(medicoRepository.findById(medico.getId())).thenReturn(Optional.of(medico));
        when(citaRepository.save(cita)).thenReturn(cita);

        assertSame(cita, citaService.crearCita(cita));

        var orden = inOrder(citaRepository, correoService);
        orden.verify(citaRepository).save(cita);
        orden.verify(correoService).enviarCorreoConfirmacion(paciente, medico, cita);
    }

    @Test
    void noFallaNiEnviaCorreoCuandoElPacienteNoTieneCorreo() {
        Cita cita = configurarAltaSinConflicto();
        pacienteConCorreo(cita, null);
        when(citaRepository.save(cita)).thenReturn(cita);

        assertSame(cita, citaService.crearCita(cita));
        verifyNoInteractions(correoService);
    }

    @Test
    void conservaLaCitaSiFallaElEnvioDelCorreo() {
        Cita cita = configurarAltaSinConflicto();
        Paciente paciente = pacienteConCorreo(cita, "paciente@example.com");
        Medico medico = medico(cita.getMedicoId());
        when(medicoRepository.findById(medico.getId())).thenReturn(Optional.of(medico));
        when(citaRepository.save(cita)).thenReturn(cita);
        doThrow(new RuntimeException("SMTP no disponible"))
                .when(correoService).enviarCorreoConfirmacion(paciente, medico, cita);

        assertSame(cita, citaService.crearCita(cita));

        verify(citaRepository).save(cita);
        verify(correoService).enviarCorreoConfirmacion(paciente, medico, cita);
    }

    @Test
    void noNotificaSiFallaLaPersistencia() {
        Cita cita = configurarAltaSinConflicto();
        when(citaRepository.save(cita)).thenThrow(new DataAccessResourceFailureException("MongoDB no disponible"));

        assertThrows(DataAccessResourceFailureException.class, () -> citaService.crearCita(cita));
        verifyNoInteractions(correoService);
    }

    @Test
    void rechazaCrearCitaConPacienteSuspendido() {
        Cita cita = cita("paciente-123", "medico-123", EstadoCita.PROGRAMADA);
        Paciente paciente = new Paciente();
        paciente.setActivo(false);
        when(pacienteRepository.findByIdAndActivoTrue(cita.getPacienteId()))
                .thenReturn(Optional.of(paciente).filter(Paciente::isActivo));

        verificarRechazoPorParticipante(cita, "El paciente no existe o está suspendido");
        verifyNoInteractions(medicoRepository);
    }

    @Test
    void rechazaCrearCitaConMedicoSuspendido() {
        Cita cita = cita("paciente-123", "medico-123", EstadoCita.PROGRAMADA);
        configurarPacienteActivo(cita, new Paciente());
        Medico medico = medico(cita.getMedicoId());
        medico.setActivo(false);
        when(medicoRepository.findByIdAndActivoTrue(cita.getMedicoId()))
                .thenReturn(Optional.of(medico).filter(Medico::isActivo));

        verificarRechazoPorParticipante(cita, "El médico no existe o está suspendido");
    }

    @Test
    void rechazaCrearCitaConPacienteInexistente() {
        Cita cita = cita("paciente-inexistente", "medico-123", EstadoCita.PROGRAMADA);
        when(pacienteRepository.findByIdAndActivoTrue(cita.getPacienteId()))
                .thenReturn(Optional.empty());

        verificarRechazoPorParticipante(cita, "El paciente no existe o está suspendido");
        verifyNoInteractions(medicoRepository);
    }

    @Test
    void rechazaCrearCitaConMedicoInexistente() {
        Cita cita = cita("paciente-123", "medico-inexistente", EstadoCita.PROGRAMADA);
        configurarPacienteActivo(cita, new Paciente());
        when(medicoRepository.findByIdAndActivoTrue(cita.getMedicoId()))
                .thenReturn(Optional.empty());

        verificarRechazoPorParticipante(cita, "El médico no existe o está suspendido");
    }

    @Test
    void cancelaCitaSinEliminarlaYUnaSegundaCancelacionEsIdempotente() {
        Cita cita = cita("paciente-123", "medico-123", EstadoCita.PROGRAMADA);
        Paciente paciente = pacienteConCorreo(cita, "paciente@example.com");
        Medico medico = medico(cita.getMedicoId());
        when(medicoRepository.findById(medico.getId())).thenReturn(Optional.of(medico));
        when(citaRepository.findById("cita-123")).thenReturn(Optional.of(cita));
        when(mongoTemplate.findAndModify(any(Query.class), any(UpdateDefinition.class), eq(Cita.class)))
                .thenAnswer(invocacion -> {
                    Query filtro = invocacion.getArgument(0);
                    UpdateDefinition cambio = invocacion.getArgument(1);
                    assertEquals(new Document("id", "cita-123").append("estado", EstadoCita.PROGRAMADA), filtro.getQueryObject());
                    assertEquals(new Document("$set", new Document("estado", EstadoCita.CANCELADA)),
                            cambio.getUpdateObject());
                    return cita.getEstado() == EstadoCita.CANCELADA ? null : cita;
                });

        assertSame(cita, citaService.cancelarCita("cita-123"));
        assertEquals(EstadoCita.CANCELADA, cita.getEstado());
        assertSame(cita, citaService.cancelarCita("cita-123"));

        var orden = inOrder(mongoTemplate, correoService);
        orden.verify(mongoTemplate).findAndModify(any(Query.class), any(UpdateDefinition.class), eq(Cita.class));
        orden.verify(correoService).enviarCorreoCancelacion(paciente, medico, cita);
        verify(correoService, times(1)).enviarCorreoCancelacion(paciente, medico, cita);
        verify(citaRepository, never()).deleteById("cita-123");
    }

    @Test
    void conservaLaCancelacionManualSiFallaElCorreo() {
        Cita cita = cita("paciente-123", "medico-123", EstadoCita.PROGRAMADA);
        Paciente paciente = pacienteConCorreo(cita, "paciente@example.com");
        Medico medico = medico(cita.getMedicoId());
        when(medicoRepository.findById(medico.getId())).thenReturn(Optional.of(medico));
        when(citaRepository.findById(cita.getId())).thenReturn(Optional.of(cita));
        when(mongoTemplate.findAndModify(any(Query.class), any(UpdateDefinition.class), eq(Cita.class))).thenReturn(cita);
        doThrow(new IllegalStateException("SMTP no disponible"))
                .when(correoService).enviarCorreoCancelacion(paciente, medico, cita);

        assertEquals(EstadoCita.CANCELADA, citaService.cancelarCita(cita.getId()).getEstado());

        verify(correoService).enviarCorreoCancelacion(paciente, medico, cita);
    }

    @Test
    void noPuedeCancelarUnaCitaAtendidaNiGenerarCorreo() {
        Cita cita = cita("paciente-123", "medico-123", EstadoCita.ATENDIDA);
        when(citaRepository.findById(cita.getId())).thenReturn(Optional.of(cita));

        var error = assertThrows(ResponseStatusException.class, () -> citaService.cancelarCita(cita.getId()));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals(EstadoCita.ATENDIDA, cita.getEstado());
        verifyNoInteractions(mongoTemplate, correoService, pacienteRepository, medicoRepository);
    }

    @Test
    void noCancelaUnaCitaConConsultaVinculadaPendienteDeCierre() {
        Cita cita = cita("paciente-123", "medico-123", EstadoCita.PROGRAMADA);
        when(citaRepository.findById(cita.getId())).thenReturn(Optional.of(cita));
        when(consultaRepository.existsByCitaId(cita.getId())).thenReturn(true);

        var error = assertThrows(ResponseStatusException.class, () -> citaService.cancelarCita(cita.getId()));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals(EstadoCita.PROGRAMADA, cita.getEstado());
        verifyNoInteractions(mongoTemplate, correoService);
    }

    @Test
    void respondeNotFoundAlCancelarCitaInexistente() {
        when(citaRepository.findById("cita-inexistente")).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> citaService.cancelarCita("cita-inexistente"));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void filtraCitasPorMedicoVinculadoAlUsuarioAutenticado() {
        Medico medico = medico("medico-123");
        when(medicoRepository.findByUsuarioId("usuario-123")).thenReturn(Optional.of(medico));

        citaService.obtenerCitasDeMedico("usuario-123");

        verify(citaRepository).findByMedicoId("medico-123");
    }

    @Test
    void rechazaListaSiElUsuarioNoTienePerfilMedico() {
        when(medicoRepository.findByUsuarioId("usuario-123")).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> citaService.obtenerCitasDeMedico("usuario-123"));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void permiteAlMedicoConsultarUnaCitaPropia() {
        Medico medico = medico("medico-123");
        Cita cita = new Cita();
        cita.setMedicoId("medico-123");
        when(medicoRepository.findByUsuarioId("usuario-123")).thenReturn(Optional.of(medico));
        when(citaRepository.findById("cita-123")).thenReturn(Optional.of(cita));

        Optional<Cita> resultado = citaService.obtenerCitaPorIdParaMedico("cita-123", "usuario-123");

        assertSame(cita, resultado.orElseThrow());
    }

    @Test
    void rechazaAlMedicoConsultarCitaDeOtroMedico() {
        Medico medico = medico("medico-123");
        Cita cita = new Cita();
        cita.setMedicoId("medico-456");
        when(medicoRepository.findByUsuarioId("usuario-123")).thenReturn(Optional.of(medico));
        when(citaRepository.findById("cita-123")).thenReturn(Optional.of(cita));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> citaService.obtenerCitaPorIdParaMedico("cita-123", "usuario-123"));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void conservaNotFoundParaCitaInexistente() {
        when(medicoRepository.findByUsuarioId("usuario-123"))
                .thenReturn(Optional.of(medico("medico-123")));
        when(citaRepository.findById("cita-inexistente")).thenReturn(Optional.empty());

        assertEquals(Optional.empty(),
                citaService.obtenerCitaPorIdParaMedico("cita-inexistente", "usuario-123"));
    }

    private void verificarRechazoPorParticipante(Cita cita, String motivo) {
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class, () -> citaService.crearCita(cita));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        assertEquals(motivo, error.getReason());
        verifyNoInteractions(citaRepository, correoService);
    }

    private Cita configurarAltaSinConflicto() {
        Cita cita = cita("paciente-123", "medico-123", EstadoCita.PROGRAMADA);
        configurarPacienteActivo(cita, new Paciente());
        configurarMedicoActivo(cita);
        when(citaRepository.buscarPosiblesTraslapes("medico-123", "paciente-123",
                cita.getFechaHora().minusMinutes(Cita.DURACION_MAXIMA), cita.calcularFin())).thenReturn(List.of());
        return cita;
    }

    private Paciente pacienteConCorreo(Cita cita, String destinatario) {
        Paciente paciente = new Paciente();
        paciente.setId(cita.getPacienteId());
        paciente.setCorreo(destinatario);
        when(pacienteRepository.findById(paciente.getId())).thenReturn(Optional.of(paciente));
        return paciente;
    }

    private void configurarPacienteActivo(Cita cita, Paciente paciente) {
        paciente.setId(cita.getPacienteId());
        paciente.setActivo(true);
        when(pacienteRepository.findByIdAndActivoTrue(cita.getPacienteId()))
                .thenReturn(Optional.of(paciente));
    }

    private void configurarMedicoActivo(Cita cita) {
        Medico medico = medico(cita.getMedicoId());
        medico.setActivo(true);
        medico.setHorariosLaborales(List.of(new HorarioLaboral(
                HorarioLaboral.Dia.de(cita.getFechaHora().getDayOfWeek()), "08:00", "14:00")));
        when(medicoRepository.findByIdAndActivoTrue(cita.getMedicoId()))
                .thenReturn(Optional.of(medico));
    }

    private Medico medico(String id) {
        Medico medico = new Medico();
        medico.setId(id);
        return medico;
    }

    private Cita cita(String pacienteId, String medicoId, EstadoCita estado) {
        Cita cita = new Cita();
        cita.setId("cita-123");
        cita.setPacienteId(pacienteId);
        cita.setMedicoId(medicoId);
        cita.setFechaHora(LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).atTime(10, 0));
        cita.setEstado(estado);
        return cita;
    }
}
