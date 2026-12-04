package mx.unam.aragon.tsp.medisync.controllers;

import java.util.List;
import java.util.Optional;

import mx.unam.aragon.tsp.medisync.models.Cita;
import mx.unam.aragon.tsp.medisync.services.CitaService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CitaControllerTest {

    @Mock
    private CitaService citaService;

    @InjectMocks
    private CitaController citaController;

    @Test
    void medicoSolicitaSoloSusCitas() {
        when(citaService.obtenerCitasDeMedico("usuario-123")).thenReturn(List.of());

        assertEquals(200, citaController.listarCitas(authentication("usuario-123", "ROLE_MEDICO"))
                .getStatusCode().value());

        verify(citaService).obtenerCitasDeMedico("usuario-123");
    }

    @Test
    void adminYRecepcionistaConservanLaListaCompleta() {
        when(citaService.obtenerTodasLasCitas()).thenReturn(List.of());

        assertEquals(200, citaController.listarCitas(authentication("admin-123", "ROLE_ADMIN"))
                .getStatusCode().value());
        assertEquals(200, citaController.listarCitas(authentication("recepcion-123", "ROLE_RECEPCIONISTA"))
                .getStatusCode().value());

        verify(citaService, times(2)).obtenerTodasLasCitas();
    }

    @Test
    void medicoConsultaCitaMedianteVerificacionDePertenencia() {
        Cita cita = new Cita();
        when(citaService.obtenerCitaPorIdParaMedico("cita-123", "usuario-123"))
                .thenReturn(Optional.of(cita));

        assertEquals(200, citaController.obtenerCitaPorId(
                "cita-123", authentication("usuario-123", "ROLE_MEDICO")).getStatusCode().value());

        verify(citaService).obtenerCitaPorIdParaMedico("cita-123", "usuario-123");
    }

    @Test
    void adminYRecepcionistaConservanConsultaPorIdSinFiltroMedico() {
        when(citaService.obtenerCitaPorId("cita-123")).thenReturn(Optional.empty());

        assertEquals(404, citaController.obtenerCitaPorId(
                "cita-123", authentication("admin-123", "ROLE_ADMIN")).getStatusCode().value());
        assertEquals(404, citaController.obtenerCitaPorId(
                "cita-123", authentication("recepcion-123", "ROLE_RECEPCIONISTA")).getStatusCode().value());

        verify(citaService, times(2)).obtenerCitaPorId("cita-123");
    }

    @Test
    void propagaNotFoundAlCancelarCitaInexistente() {
        when(citaService.cancelarCita("cita-inexistente"))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> citaController.cancelarCita("cita-inexistente"));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    private Authentication authentication(String usuarioId, String rol) {
        return new UsernamePasswordAuthenticationToken(
                usuarioId, null, List.of(new SimpleGrantedAuthority(rol)));
    }
}
