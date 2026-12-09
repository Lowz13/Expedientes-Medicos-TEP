package mx.unam.aragon.tsp.medisync.services;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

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
import static org.mockito.Mockito.doAnswer;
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

        Paciente paciente = pacienteConCorreo("paciente-123");
        Cita futura = cita("futura", paciente.getId(), medico.getId(), 1, EstadoCita.PROGRAMADA);
        Cita pasada = cita("pasada", paciente.getId(), medico.getId(), -1, EstadoCita.PROGRAMADA);
        Cita atendida = cita("atendida", paciente.getId(), medico.getId(), 1, EstadoCita.ATENDIDA);
        Cita cancelada = cita("cancelada", paciente.getId(), medico.getId(), 1, EstadoCita.CANCELADA);
        Cita ajena = cita("ajena", paciente.getId(), "otro-medico", 1, EstadoCita.PROGRAMADA);
        simularMongo(List.of(futura, pasada, atendida, cancelada, ajena));

        LocalDateTime antesDeSuspender = LocalDateTime.now();
        assertFalse(cambiarEstado.test(false));
        assertFalse(medico.isActivo());
        assertFalse(usuario.isActivo());
        verificarActualizacionDeCitas("medicoId", medico.getId(), futura.getId(), antesDeSuspender);
        assertEquals(EstadoCita.CANCELADA, futura.getEstado());
        assertEquals(EstadoCita.PROGRAMADA, pasada.getEstado());
        assertEquals(EstadoCita.ATENDIDA, atendida.getEstado());
        assertEquals(EstadoCita.CANCELADA, cancelada.getEstado());
        assertEquals(EstadoCita.PROGRAMADA, ajena.getEstado());
        verify(correoService).enviarCorreoCancelacion(paciente, medico, futura);

        assertTrue(cambiarEstado.test(true));
        assertTrue(medico.isActivo());
        assertTrue(usuario.isActivo());
        verify(usuarioRepository, times(2)).save(usuario);
        verifyNoMoreInteractions(mongoTemplate);
        verifyNoInteractions(citaRepository);
        verifyNoMoreInteractions(correoService);
    }

    @Test
    void suspendePacienteYCancelaSoloSusCitasFuturasProgramadas() {
        Paciente paciente = pacienteRegistrado();
        PacienteService pacienteService = new PacienteService(pacienteRepository, citaService);

        paciente.setCorreo("paciente@example.com");
        Medico medico = medicoRegistrado();
        Cita futura = cita("futura", paciente.getId(), medico.getId(), 1, EstadoCita.PROGRAMADA);
        Cita ajena = cita("ajena", "otro-paciente", medico.getId(), 1, EstadoCita.PROGRAMADA);
        simularMongo(List.of(futura, ajena));

        LocalDateTime antesDeSuspender = LocalDateTime.now();
        assertFalse(pacienteService.cambiarEstadoPaciente(paciente.getId(), false).isActivo());
        verificarActualizacionDeCitas("pacienteId", paciente.getId(), futura.getId(), antesDeSuspender);
        assertEquals(EstadoCita.CANCELADA, futura.getEstado());
        assertEquals(EstadoCita.PROGRAMADA, ajena.getEstado());
        verify(correoService).enviarCorreoCancelacion(paciente, medico, futura);

        assertTrue(pacienteService.cambiarEstadoPaciente(paciente.getId(), true).isActivo());
        verifyNoMoreInteractions(mongoTemplate, correoService);
        verifyNoInteractions(citaRepository);
    }

    @Test
    void devuelveErrorSiFallaLaCancelacionYNotificaSoloLasQuePudoConfirmar() {
        Paciente paciente = pacienteRegistrado();
        paciente.setCorreo("paciente@example.com");
        Medico medico = medicoRegistrado();
        Cita primera = cita("primera", paciente.getId(), medico.getId(), 1, EstadoCita.PROGRAMADA);
        Cita segunda = cita("segunda", paciente.getId(), medico.getId(), 2, EstadoCita.PROGRAMADA);
        PacienteService pacienteService = new PacienteService(pacienteRepository, citaService);
        when(mongoTemplate.find(any(Query.class), eq(Cita.class)))
                .thenReturn(List.of(primera, segunda), List.of(segunda));
        when(mongoTemplate.findAndModify(any(Query.class), any(UpdateDefinition.class), eq(Cita.class)))
                .thenReturn(primera)
                .thenThrow(new DataAccessResourceFailureException("MongoDB no disponible"))
                .thenReturn(segunda);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> pacienteService.cambiarEstadoPaciente(paciente.getId(), false));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
        assertFalse(paciente.isActivo());
        assertEquals(EstadoCita.CANCELADA, primera.getEstado());
        assertEquals(EstadoCita.PROGRAMADA, segunda.getEstado());
        verify(correoService).enviarCorreoCancelacion(paciente, medico, primera);
        verifyNoMoreInteractions(correoService);

        assertFalse(pacienteService.cambiarEstadoPaciente(paciente.getId(), false).isActivo());
        assertEquals(EstadoCita.CANCELADA, segunda.getEstado());
        verify(mongoTemplate, times(3))
                .findAndModify(any(Query.class), any(UpdateDefinition.class), eq(Cita.class));
        verify(correoService).enviarCorreoCancelacion(paciente, medico, segunda);
        verifyNoMoreInteractions(correoService);
    }

    @Test
    void unFalloSmtpNoBloqueaLosDemasAvisosNiRevierteLaSuspension() {
        Paciente paciente = pacienteRegistrado();
        paciente.setCorreo("paciente@example.com");
        Medico medico = medicoRegistrado();
        Cita primera = cita("primera", paciente.getId(), medico.getId(), 1, EstadoCita.PROGRAMADA);
        Cita segunda = cita("segunda", paciente.getId(), medico.getId(), 2, EstadoCita.PROGRAMADA);
        simularMongo(List.of(primera, segunda));
        doAnswer(invocacion -> {
            assertFalse(Thread.holdsLock(citaService));
            throw new IllegalStateException("SMTP no disponible");
        }).when(correoService).enviarCorreoCancelacion(paciente, medico, primera);
        PacienteService pacienteService = new PacienteService(pacienteRepository, citaService);

        assertFalse(pacienteService.cambiarEstadoPaciente(paciente.getId(), false).isActivo());

        assertEquals(EstadoCita.CANCELADA, primera.getEstado());
        assertEquals(EstadoCita.CANCELADA, segunda.getEstado());
        verify(correoService).enviarCorreoCancelacion(paciente, medico, primera);
        verify(correoService).enviarCorreoCancelacion(paciente, medico, segunda);
    }

    @Test
    void noAvisaSiLaCitaCandidataYaNoCumpleElFiltroAlActualizar() {
        Paciente paciente = pacienteRegistrado();
        var candidata = cita("candidata", paciente.getId(), "medico-123", 1, EstadoCita.PROGRAMADA);
        when(mongoTemplate.find(any(Query.class), eq(Cita.class))).thenReturn(List.of(candidata));
        when(mongoTemplate.findAndModify(any(Query.class), any(UpdateDefinition.class), eq(Cita.class))).thenReturn(null);
        PacienteService pacienteService = new PacienteService(pacienteRepository, citaService);

        assertFalse(pacienteService.cambiarEstadoPaciente(paciente.getId(), false).isActivo());

        verifyNoInteractions(correoService);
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

    private Paciente pacienteConCorreo(String id) {
        Paciente paciente = new Paciente();
        paciente.setId(id);
        paciente.setCorreo("paciente@example.com");
        when(pacienteRepository.findById(id)).thenReturn(Optional.of(paciente));
        return paciente;
    }

    private Medico medicoRegistrado() {
        Medico medico = new Medico();
        medico.setId("medico-123");
        when(medicoRepository.findById(medico.getId())).thenReturn(Optional.of(medico));
        return medico;
    }

    private Cita cita(String id, String pacienteId, String medicoId, int dias, EstadoCita estado) {
        Cita cita = new Cita();
        cita.setId(id);
        cita.setPacienteId(pacienteId);
        cita.setMedicoId(medicoId);
        cita.setFechaHora(LocalDateTime.now().plusDays(dias));
        cita.setEstado(estado);
        return cita;
    }

    private void simularMongo(List<Cita> citas) {
        when(mongoTemplate.find(any(Query.class), eq(Cita.class))).thenAnswer(invocacion -> {
            Query consulta = invocacion.getArgument(0);
            return citas.stream().filter(cita -> coincide(cita, consulta.getQueryObject())).toList();
        });
        when(mongoTemplate.findAndModify(any(Query.class), any(UpdateDefinition.class), eq(Cita.class)))
                .thenAnswer(invocacion -> {
                    Query consulta = invocacion.getArgument(0);
                    return citas.stream().filter(cita -> cita.getId().equals(consulta.getQueryObject().get("id")))
                            .filter(cita -> coincide(cita, consulta.getQueryObject())).findFirst().orElse(null);
                });
    }

    private boolean coincide(Cita cita, Document filtro) {
        LocalDateTime corte = filtro.get("fechaHora", Document.class).get("$gt", LocalDateTime.class);
        return cita.getEstado() == filtro.get("estado") && cita.getFechaHora().isAfter(corte)
                && filtro.getOrDefault("medicoId", cita.getMedicoId()).equals(cita.getMedicoId())
                && filtro.getOrDefault("pacienteId", cita.getPacienteId()).equals(cita.getPacienteId());
    }

    private void verificarActualizacionDeCitas(
            String campo, String id, String citaId, LocalDateTime antesDeSuspender) {
        ArgumentCaptor<Query> consulta = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<Query> cambio = ArgumentCaptor.forClass(Query.class);
        ArgumentCaptor<UpdateDefinition> actualizacion = ArgumentCaptor.forClass(UpdateDefinition.class);
        verify(mongoTemplate).find(consulta.capture(), eq(Cita.class));
        verify(mongoTemplate).findAndModify(cambio.capture(), actualizacion.capture(), eq(Cita.class));

        Document filtro = consulta.getValue().getQueryObject();
        LocalDateTime corte = filtro.get("fechaHora", Document.class).get("$gt", LocalDateTime.class);
        assertFalse(corte.isBefore(antesDeSuspender));
        assertFalse(corte.isAfter(LocalDateTime.now()));
        assertEquals(new Document(campo, id)
                .append("estado", EstadoCita.PROGRAMADA)
                .append("fechaHora", new Document("$gt", corte)), filtro);
        assertEquals(new Document(filtro).append("id", citaId), cambio.getValue().getQueryObject());
        assertEquals(new Document("$set", new Document("estado", EstadoCita.CANCELADA)),
                actualizacion.getValue().getUpdateObject());
    }
}
