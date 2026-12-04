package mx.unam.aragon.tsp.medisync.services;

import java.time.LocalDateTime;
import java.util.Optional;

import mx.unam.aragon.tsp.medisync.models.Cita;
import mx.unam.aragon.tsp.medisync.models.EstadoCita;
import mx.unam.aragon.tsp.medisync.models.Medico;
import mx.unam.aragon.tsp.medisync.models.Paciente;
import mx.unam.aragon.tsp.medisync.repositories.CitaRepository;
import mx.unam.aragon.tsp.medisync.repositories.MedicoRepository;
import mx.unam.aragon.tsp.medisync.repositories.PacienteRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.mockito.ArgumentMatchers.anyString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CitaServiceTest {

    @Mock
    private CitaRepository citaRepository;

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
        when(citaRepository.existsByMedicoIdAndFechaHoraAndEstadoNot(
                "medico-123", cita.getFechaHora(), EstadoCita.CANCELADA)).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> citaService.crearCita(cita));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(citaRepository, never()).save(cita);
    }

    @Test
    void notificaAlCorreoDelPacienteCuandoNoExisteConflicto() {
        Cita cita = cita("paciente-123", "medico-123", EstadoCita.PROGRAMADA);
        Paciente paciente = new Paciente();
        paciente.setCorreo("paciente@example.com");
        when(citaRepository.existsByMedicoIdAndFechaHoraAndEstadoNot(
                "medico-123", cita.getFechaHora(), EstadoCita.CANCELADA)).thenReturn(false);
        when(citaRepository.save(cita)).thenReturn(cita);
        when(pacienteRepository.findByIdAndActivoTrue("paciente-123")).thenReturn(Optional.of(paciente));

        assertSame(cita, citaService.crearCita(cita));

        verify(correoService).enviarCorreoConfirmacion(
                "paciente@example.com", cita.getFechaHora().toString());
    }

    @Test
    void noFallaNiEnviaCorreoCuandoElPacienteNoTieneCorreo() {
        Cita cita = cita("paciente-123", "medico-123", EstadoCita.PROGRAMADA);
        Paciente paciente = new Paciente();
        when(citaRepository.existsByMedicoIdAndFechaHoraAndEstadoNot(
                "medico-123", cita.getFechaHora(), EstadoCita.CANCELADA)).thenReturn(false);
        when(citaRepository.save(cita)).thenReturn(cita);
        when(pacienteRepository.findByIdAndActivoTrue("paciente-123")).thenReturn(Optional.of(paciente));

        assertSame(cita, citaService.crearCita(cita));

        verify(correoService, never()).enviarCorreoConfirmacion(
                anyString(), anyString());
    }

    @Test
    void conservaLaCitaSiFallaElEnvioDelCorreo() {
        Cita cita = cita("paciente-123", "medico-123", EstadoCita.PROGRAMADA);
        Paciente paciente = new Paciente();
        paciente.setCorreo("paciente@example.com");
        when(citaRepository.existsByMedicoIdAndFechaHoraAndEstadoNot(
                "medico-123", cita.getFechaHora(), EstadoCita.CANCELADA)).thenReturn(false);
        when(citaRepository.save(cita)).thenReturn(cita);
        when(pacienteRepository.findByIdAndActivoTrue("paciente-123")).thenReturn(Optional.of(paciente));
        doThrow(new RuntimeException("SMTP no disponible"))
                .when(correoService).enviarCorreoConfirmacion(anyString(), anyString());

        assertSame(cita, citaService.crearCita(cita));

        verify(citaRepository).save(cita);
    }

    @Test
    void cancelaCitaSinEliminarlaYUnaSegundaCancelacionEsIdempotente() {
        Cita cita = cita("paciente-123", "medico-123", EstadoCita.PROGRAMADA);
        when(citaRepository.findById("cita-123")).thenReturn(Optional.of(cita));
        when(citaRepository.save(cita)).thenReturn(cita);

        assertSame(cita, citaService.cancelarCita("cita-123"));
        assertEquals(EstadoCita.CANCELADA, cita.getEstado());
        assertSame(cita, citaService.cancelarCita("cita-123"));

        verify(citaRepository).save(cita);
        verify(citaRepository, never()).deleteById("cita-123");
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

    private Medico medico(String id) {
        Medico medico = new Medico();
        medico.setId(id);
        return medico;
    }

    private Cita cita(String pacienteId, String medicoId, EstadoCita estado) {
        Cita cita = new Cita();
        cita.setPacienteId(pacienteId);
        cita.setMedicoId(medicoId);
        cita.setFechaHora(LocalDateTime.of(2026, 12, 4, 10, 0));
        cita.setEstado(estado);
        return cita;
    }
}
