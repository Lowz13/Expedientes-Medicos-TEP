package mx.unam.aragon.tsp.medisync.services;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.function.Predicate;

import com.mongodb.client.result.UpdateResult;
import mx.unam.aragon.tsp.medisync.dtos.PacienteRequestDTO;
import mx.unam.aragon.tsp.medisync.models.Cita;
import mx.unam.aragon.tsp.medisync.models.EstadoCita;
import mx.unam.aragon.tsp.medisync.models.Medico;
import mx.unam.aragon.tsp.medisync.models.Paciente;
import mx.unam.aragon.tsp.medisync.models.Rol;
import mx.unam.aragon.tsp.medisync.models.Usuario;
import mx.unam.aragon.tsp.medisync.repositories.CitaRepository;
import mx.unam.aragon.tsp.medisync.repositories.MedicoRepository;
import mx.unam.aragon.tsp.medisync.repositories.PacienteRepository;
import mx.unam.aragon.tsp.medisync.repositories.UsuarioRepository;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.UpdateDefinition;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SuspensionCitasTest {

    @Mock
    private MongoTemplate mongoTemplate;

    @Mock
    private CitaRepository citaRepository;

    @Mock
    private CorreoService correoService;

    @Mock
    private MedicoRepository medicoRepository;

    @Mock
    private PacienteRepository pacienteRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private CitaService citaService;

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void suspendeMedicoYCuentaYCancelaSoloSusCitasFuturasProgramadas(boolean desdeUsuarios) {
        Medico medico = new Medico();
        medico.setId("medico-123");
        medico.setUsuarioId("usuario-123");
        Usuario usuario = new Usuario();
        usuario.setId(medico.getUsuarioId());
        usuario.setRol(Rol.MEDICO);
        when(medicoRepository.findById(medico.getId())).thenReturn(Optional.of(medico));
        when(usuarioRepository.findById(medico.getUsuarioId())).thenReturn(Optional.of(usuario));
        when(medicoRepository.save(medico)).thenReturn(medico);
        MedicoService medicoService = new MedicoService(
                medicoRepository, usuarioRepository, passwordEncoder, citaService);

        Predicate<Boolean> cambiarEstado = activo -> medicoService.cambiarEstadoMedico(medico.getId(), activo).isActivo();
        if (desdeUsuarios) {
            Usuario admin = new Usuario();
            admin.setId("admin");
            admin.setRol(Rol.ADMIN);
            when(usuarioRepository.findById(admin.getId())).thenReturn(Optional.of(admin));
            when(medicoRepository.findByUsuarioId(usuario.getId())).thenReturn(Optional.of(medico));
            UsuarioService usuarioService = new UsuarioService(
                    usuarioRepository, medicoRepository, medicoService, citaService, passwordEncoder);
            cambiarEstado = activo -> usuarioService.cambiarEstado(usuario.getId(), activo, admin.getId()).isActivo();
        }

        LocalDateTime antesDeSuspender = LocalDateTime.now();
        assertFalse(cambiarEstado.test(false));
        assertFalse(medico.isActivo());
        assertFalse(usuario.isActivo());
        verificarActualizacionDeCitas("medicoId", medico.getId(), antesDeSuspender);

        assertTrue(cambiarEstado.test(true));
        assertTrue(medico.isActivo());
        assertTrue(usuario.isActivo());
        verify(usuarioRepository, times(2)).save(usuario);
        verifyNoMoreInteractions(mongoTemplate);
        verifyNoInteractions(citaRepository, correoService);
    }

    @Test
    void suspendePacienteYCancelaSoloSusCitasFuturasProgramadas() {
        Paciente paciente = pacienteRegistrado();
        PacienteService pacienteService = new PacienteService(pacienteRepository, citaService);

        LocalDateTime antesDeSuspender = LocalDateTime.now();
        assertFalse(pacienteService.cambiarEstadoPaciente(paciente.getId(), false).isActivo());
        verificarActualizacionDeCitas("pacienteId", paciente.getId(), antesDeSuspender);

        assertTrue(pacienteService.cambiarEstadoPaciente(paciente.getId(), true).isActivo());
        verifyNoMoreInteractions(mongoTemplate);
        verifyNoInteractions(citaRepository, correoService);
    }

    @Test
    void devuelveErrorSiFallaLaCancelacionYPermiteReintentarLaSuspension() {
        Paciente paciente = pacienteRegistrado();
        PacienteService pacienteService = new PacienteService(pacienteRepository, citaService);
        when(mongoTemplate.updateMulti(any(Query.class), any(UpdateDefinition.class), eq(Cita.class)))
                .thenThrow(new DataAccessResourceFailureException("MongoDB no disponible"))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> pacienteService.cambiarEstadoPaciente(paciente.getId(), false));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
        assertFalse(paciente.isActivo());
        assertFalse(pacienteService.cambiarEstadoPaciente(paciente.getId(), false).isActivo());
        verify(mongoTemplate, times(2))
                .updateMulti(any(Query.class), any(UpdateDefinition.class), eq(Cita.class));
    }

    @Test
    void editarDatosBasicosDePacienteConservaLosCamposClinicosOmitidos() {
        Paciente paciente = new Paciente();
        paciente.setId("paciente-123");
        paciente.setAlergias("Registro de alergias");
        paciente.setAntecedentes("Registro de antecedentes");
        when(pacienteRepository.findByIdAndActivoTrue(paciente.getId())).thenReturn(Optional.of(paciente));
        when(pacienteRepository.save(paciente)).thenReturn(paciente);
        PacienteService servicio = new PacienteService(pacienteRepository, citaService);
        var datosBasicos = new PacienteRequestDTO();
        datosBasicos.setNombre("Ana");
        datosBasicos.setApellidoPaterno("Pérez");
        datosBasicos.setApellidoMaterno("Ruiz");
        datosBasicos.setFechaNacimiento(LocalDate.of(1990, 1, 1));
        datosBasicos.setTelefono("5555555555");

        servicio.actualizarPaciente(paciente.getId(), datosBasicos);

        assertEquals("Ana", paciente.getNombre());
        assertEquals("Registro de alergias", paciente.getAlergias());
        assertEquals("Registro de antecedentes", paciente.getAntecedentes());
        verify(pacienteRepository).save(paciente);
    }

    private Paciente pacienteRegistrado() {
        Paciente paciente = new Paciente();
        paciente.setId("paciente-123");
        when(pacienteRepository.findById(paciente.getId())).thenReturn(Optional.of(paciente));
        when(pacienteRepository.save(paciente)).thenReturn(paciente);
        return paciente;
    }

    private void verificarActualizacionDeCitas(String campo, String id, LocalDateTime antesDeSuspender) {
        ArgumentCaptor<Query> consulta = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<UpdateDefinition> actualizacion = ArgumentCaptor.forClass(UpdateDefinition.class);
        verify(mongoTemplate).updateMulti(consulta.capture(), actualizacion.capture(), eq(Cita.class));

        Document filtro = consulta.getValue().getQueryObject();
        LocalDateTime corte = filtro.get("fechaHora", Document.class).get("$gt", LocalDateTime.class);
        assertFalse(corte.isBefore(antesDeSuspender));
        assertFalse(corte.isAfter(LocalDateTime.now()));
        assertEquals(new Document(campo, id)
                .append("estado", EstadoCita.PROGRAMADA)
                .append("fechaHora", new Document("$gt", corte)), filtro);
        assertEquals(new Document("$set", new Document("estado", EstadoCita.CANCELADA)),
                actualizacion.getValue().getUpdateObject());
    }
}
