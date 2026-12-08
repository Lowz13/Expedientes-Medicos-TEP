package mx.unam.aragon.tsp.medisync.controllers;

import java.util.List;
import java.util.Optional;

import mx.unam.aragon.tsp.medisync.dtos.UsuarioRequestDto;
import mx.unam.aragon.tsp.medisync.dtos.UsuarioResponseDto;
import mx.unam.aragon.tsp.medisync.models.Rol;
import mx.unam.aragon.tsp.medisync.models.Usuario;
import mx.unam.aragon.tsp.medisync.repositories.UsuarioRepository;
import mx.unam.aragon.tsp.medisync.security.JwtAuthenticationFilter;
import mx.unam.aragon.tsp.medisync.security.JwtUtil;
import mx.unam.aragon.tsp.medisync.security.SecurityConfig;
import mx.unam.aragon.tsp.medisync.services.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringJUnitConfig(UsuarioControllerSecurityTest.Config.class)
@WebAppConfiguration
class UsuarioControllerSecurityTest {

    @Autowired private WebApplicationContext contexto;
    @Autowired private UsuarioService servicio;
    @Autowired private UsuarioRepository repositorio;
    @Autowired private JwtUtil jwt;
    private MockMvc mvc;

    @BeforeEach
    void configurarMvc() {
        reset(servicio, repositorio);
        mvc = MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity()).build();
    }

    @ParameterizedTest
    @ValueSource(strings = {"MEDICO", "RECEPCIONISTA"})
    void usuariosDelPersonalSinRolAdminNoPuedenUsarEndpointsAdministrativos(String rol) throws Exception {
        var personal = user("personal").roles(rol);
        mvc.perform(get("/api/usuarios").with(personal)).andExpect(status().isForbidden());
        mvc.perform(get("/api/usuarios/cuenta").with(personal)).andExpect(status().isForbidden());
        mvc.perform(post("/api/usuarios").with(personal)).andExpect(status().isForbidden());
        mvc.perform(put("/api/usuarios/cuenta").with(personal)).andExpect(status().isForbidden());
        mvc.perform(patch("/api/usuarios/cuenta/estado").with(personal)).andExpect(status().isForbidden());
        mvc.perform(patch("/api/usuarios/cuenta/password").with(personal)).andExpect(status().isForbidden());
        verifyNoInteractions(servicio);
    }

    @Test
    void deleteEstaBloqueadoInclusoParaAdmin() throws Exception {
        mvc.perform(delete("/api/usuarios/cuenta").with(user("admin").roles("ADMIN")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(servicio, repositorio);
    }

    @Test
    void lasRespuestasDeListadoYDetalleExcluyenCredenciales() throws Exception {
        Usuario cuenta = cuenta("cuenta", Rol.RECEPCIONISTA);
        cuenta.setPasswordHash("hash-privado");
        cuenta.revocarSesiones();
        var dto = new UsuarioResponseDto(cuenta);
        when(servicio.listarUsuarios(true)).thenReturn(List.of(dto));
        when(servicio.consultarUsuario(cuenta.getId())).thenReturn(dto);

        mvc.perform(get("/api/usuarios").param("incluirSuspendidos", "true").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("cuenta"))
                .andExpect(jsonPath("$[0].password").doesNotExist())
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist())
                .andExpect(jsonPath("$[0].versionSesion").doesNotExist())
                .andExpect(jsonPath("$[0].token").doesNotExist());

        mvc.perform(get("/api/usuarios/cuenta").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("cuenta"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(jsonPath("$.versionSesion").doesNotExist());
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"ADMIN", "RECEPCIONISTA"})
    void adminPuedeRegistrarUnUsuarioConNombreDeRol(Rol rol) throws Exception {
        when(servicio.crearUsuario(any(UsuarioRequestDto.class))).thenAnswer(invocacion -> {
            UsuarioRequestDto dto = invocacion.getArgument(0);
            assertEquals(rol, dto.getRol());
            return new UsuarioResponseDto(cuenta("nueva-cuenta", dto.getRol()));
        });

        mvc.perform(post("/api/usuarios").with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content(solicitudAlta("\"" + rol.name() + "\"")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value(rol.name()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"PACIENTE\"", "0"})
    void rolDesconocidoUOrdinalEnJsonProduce400(String rolJson) throws Exception {
        mvc.perform(post("/api/usuarios").with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content(solicitudAlta(rolJson)))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(servicio);
    }

    private String solicitudAlta(String rolJson) {
        return """
                {
                  "username": "recepcion",
                  "nombre": "Ana",
                  "apellidoPaterno": "Pérez",
                  "fechaNacimiento": "1990-01-01",
                  "correo": "ana@example.com",
                  "password": "password-de-prueba",
                  "telefono": "5555555555",
                  "rol": %s
                }
                """.formatted(rolJson);
    }

    @Test
    void patchDeEstadoUtilizaIdentidadAutenticada() throws Exception {
        Usuario cuenta = cuenta("cuenta", Rol.RECEPCIONISTA);
        cuenta.setActivo(false);
        when(servicio.cambiarEstado("cuenta", false, "admin-del-contexto"))
                .thenReturn(new UsuarioResponseDto(cuenta));

        mvc.perform(patch("/api/usuarios/cuenta/estado").with(user("admin-del-contexto").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"activo\": false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));
        verify(servicio).cambiarEstado("cuenta", false, "admin-del-contexto");
    }

    @Test
    void jwtDeUnaCuentaSuspendidaDejaDeDarAccesoAUnRecursoProtegido() throws Exception {
        Usuario admin = cuenta("admin", Rol.ADMIN);
        when(repositorio.findById(admin.getId())).thenReturn(Optional.of(admin));
        String token = "Bearer " + jwt.generarToken(admin);

        mvc.perform(get("/api/usuarios").header("Authorization", token)).andExpect(status().isOk());

        admin.setActivo(false);
        mvc.perform(get("/api/usuarios").header("Authorization", token)).andExpect(status().isUnauthorized());
    }

    @Test
    void jwtAnteriorAlCambioDePasswordFallaAunqueLaCuentaEsteActiva() throws Exception {
        Usuario admin = cuenta("admin", Rol.ADMIN);
        when(repositorio.findById(admin.getId())).thenReturn(Optional.of(admin));
        String anterior = "Bearer " + jwt.generarToken(admin);
        admin.cambiarPasswordHash("hash-nuevo");
        String vigente = "Bearer " + jwt.generarToken(admin);

        mvc.perform(get("/api/usuarios").header("Authorization", anterior)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/usuarios").header("Authorization", vigente)).andExpect(status().isOk());
    }

    private Usuario cuenta(String id, Rol rol) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setUsername(id);
        usuario.setRol(rol);
        return usuario;
    }

    @Configuration
    @EnableWebMvc
    @Import({SecurityConfig.class, UsuarioController.class, ErroresAgendaControllerAdvice.class})
    static class Config {
        @Bean
        UsuarioService usuarioService() {
            return mock(UsuarioService.class);
        }

        @Bean
        UsuarioRepository usuarioRepository() {
            return mock(UsuarioRepository.class);
        }

        @Bean
        JwtUtil jwtUtil() {
            return new JwtUtil("clave-exclusiva-para-pruebas-automatizadas", 60000);
        }

        @Bean
        JwtAuthenticationFilter jwtAuthenticationFilter(JwtUtil jwt, UsuarioRepository usuarios) {
            return new JwtAuthenticationFilter(jwt, usuarios);
        }
    }
}
