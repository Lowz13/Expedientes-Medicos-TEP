package mx.unam.aragon.tsp.medisync.services;

import java.util.Optional;

import mx.unam.aragon.tsp.medisync.models.Cita;
import mx.unam.aragon.tsp.medisync.models.Medico;
import mx.unam.aragon.tsp.medisync.repositories.CitaRepository;
import mx.unam.aragon.tsp.medisync.repositories.MedicoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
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

    @InjectMocks
    private CitaService citaService;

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
}
