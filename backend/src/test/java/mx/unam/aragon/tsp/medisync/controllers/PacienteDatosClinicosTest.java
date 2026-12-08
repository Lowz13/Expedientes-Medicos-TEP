package mx.unam.aragon.tsp.medisync.controllers;

import java.util.List;
import java.util.Optional;

import mx.unam.aragon.tsp.medisync.models.Paciente;
import mx.unam.aragon.tsp.medisync.repositories.PacienteRepository;
import mx.unam.aragon.tsp.medisync.security.JwtAuthenticationFilter;
import mx.unam.aragon.tsp.medisync.security.JwtUtil;
import mx.unam.aragon.tsp.medisync.security.SecurityConfig;
import mx.unam.aragon.tsp.medisync.repositories.UsuarioRepository;
import mx.unam.aragon.tsp.medisync.services.CitaService;
import mx.unam.aragon.tsp.medisync.services.PacienteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringJUnitConfig(PacienteDatosClinicosTest.Config.class)
@WebAppConfiguration
class PacienteDatosClinicosTest {

    @Autowired private WebApplicationContext contexto;
    @Autowired private PacienteRepository pacientes;
    private MockMvc mvc;

    @BeforeEach
    void preparar() {
        reset(pacientes);
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "MEDICO"})
    void consultaLosDatosClinicosDePacientesActivosYSuspendidos(String rol) throws Exception {
        Paciente activo = paciente("activo", true);
        Paciente suspendido = paciente("suspendido", false);
        when(pacientes.findById("activo")).thenReturn(Optional.of(activo));
        when(pacientes.findById("suspendido")).thenReturn(Optional.of(suspendido));

        for (Paciente paciente : List.of(activo, suspendido)) {
            mvc.perform(get("/api/pacientes/{id}/datos-clinicos", paciente.getId()).with(user("personal").roles(rol)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.alergias").value(paciente.getAlergias()))
                    .andExpect(jsonPath("$.antecedentes").value(paciente.getAntecedentes()));
        }
    }

    @Test
    void recepcionNoPuedeConsultarElEndpointClinico() throws Exception {
        mvc.perform(get("/api/pacientes/paciente/datos-clinicos").with(user("personal").roles("RECEPCIONISTA")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(pacientes);
    }

    @Test
    void recepcionConservaElAccesoALasRespuestasBasicasSinExponerDatosClinicos() throws Exception {
        Paciente paciente = paciente("paciente", true);
        when(pacientes.findByActivoTrue()).thenReturn(List.of(paciente));
        when(pacientes.findByIdAndActivoTrue("paciente")).thenReturn(Optional.of(paciente));

        mvc.perform(get("/api/pacientes").with(user("personal").roles("RECEPCIONISTA")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("paciente"))
                .andExpect(jsonPath("$[0].alergias").doesNotExist())
                .andExpect(jsonPath("$[0].antecedentes").doesNotExist());
        mvc.perform(get("/api/pacientes/paciente").with(user("personal").roles("RECEPCIONISTA")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alergias").doesNotExist())
                .andExpect(jsonPath("$.antecedentes").doesNotExist());
    }

    @Test
    void elListadoAdministrativoIncluyeSuspendidosSinDevolverDatosClinicos() throws Exception {
        when(pacientes.findAll()).thenReturn(List.of(paciente("suspendido", false)));

        mvc.perform(get("/api/pacientes/todos").with(user("personal").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].activo").value(false))
                .andExpect(jsonPath("$[0].alergias").doesNotExist())
                .andExpect(jsonPath("$[0].antecedentes").doesNotExist());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "RECEPCIONISTA"})
    void editarSoloDatosAdministrativosConservaElContenidoClinico(String rol) throws Exception {
        Paciente paciente = paciente("paciente", true);
        when(pacientes.findByIdAndActivoTrue("paciente")).thenReturn(Optional.of(paciente));
        when(pacientes.save(paciente)).thenReturn(paciente);
        when(pacientes.findById("paciente")).thenReturn(Optional.of(paciente));

        mvc.perform(put("/api/pacientes/paciente").with(user("personal").roles(rol))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {
                                  "nombre": "Ana",
                                  "apellidoPaterno": "Pérez",
                                  "apellidoMaterno": "García",
                                  "fechaNacimiento": "1990-05-14",
                                  "telefono": "5555555555"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alergias").doesNotExist())
                .andExpect(jsonPath("$.antecedentes").doesNotExist());

        assertEquals("5555555555", paciente.getTelefono());
        mvc.perform(get("/api/pacientes/paciente/datos-clinicos").with(user("medico").roles("MEDICO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alergias").value("Sin alergias conocidas"))
                .andExpect(jsonPath("$.antecedentes").value("Antecedente registrado"));
    }

    private Paciente paciente(String id, boolean activo) {
        Paciente paciente = new Paciente();
        paciente.setId(id);
        paciente.setActivo(activo);
        paciente.setAlergias("Sin alergias conocidas");
        paciente.setAntecedentes("Antecedente registrado");
        return paciente;
    }

    @Configuration
    @EnableWebMvc
    @Import({SecurityConfig.class, PacienteController.class})
    static class Config {
        @Bean
        PacienteRepository pacienteRepository() {
            return mock(PacienteRepository.class);
        }

        @Bean
        PacienteService pacienteService(PacienteRepository pacientes) {
            return new PacienteService(pacientes, mock(CitaService.class));
        }

        @Bean
        JwtAuthenticationFilter jwtAuthenticationFilter() {
            return new JwtAuthenticationFilter(mock(JwtUtil.class), mock(UsuarioRepository.class));
        }
    }
}
