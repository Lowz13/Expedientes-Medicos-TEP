package mx.unam.aragon.tsp.medisync.controllers;

import java.util.List;

import mx.unam.aragon.tsp.medisync.dtos.MedicoRequestDTO;
import mx.unam.aragon.tsp.medisync.services.MedicoService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = MedicoControllerAuthorizationTest.TestConfig.class)
class MedicoControllerAuthorizationTest {

    @Autowired
    private MedicoController medicoController;

    @AfterEach
    void limpiarContextoDeSeguridad() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void recepcionistaPuedeConsultarMedicosPeroNoEditarlos() {
        autenticarComo("RECEPCIONISTA");

        assertEquals(200, medicoController.listarMedicos(null).getStatusCode().value());
        assertThrows(AccessDeniedException.class,
                () -> medicoController.actualizarMedico("medico-123", new MedicoRequestDTO()));
    }

    @Test
    void adminPuedeEditarMedicos() {
        autenticarComo("ADMIN");

        assertEquals(200, medicoController.actualizarMedico(
                "medico-123", new MedicoRequestDTO()).getStatusCode().value());
    }

    private void autenticarComo(String rol) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "usuario-123", null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + rol))));
    }

    @Configuration
    @EnableMethodSecurity
    static class TestConfig {

        @Bean
        MedicoService medicoService() {
            return mock(MedicoService.class);
        }

        @Bean
        MedicoController medicoController(MedicoService medicoService) {
            return new MedicoController(medicoService);
        }
    }
}
