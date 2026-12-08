package mx.unam.aragon.tsp.medisync.services;

import java.time.LocalDateTime;
import java.util.Optional;

import com.mongodb.client.result.UpdateResult;
import mx.unam.aragon.tsp.medisync.models.Cita;
import mx.unam.aragon.tsp.medisync.models.EstadoCita;
import mx.unam.aragon.tsp.medisync.models.Medico;
import mx.unam.aragon.tsp.medisync.models.Paciente;
import mx.unam.aragon.tsp.medisync.models.Usuario;
import mx.unam.aragon.tsp.medisync.repositories.CitaRepository;
import mx.unam.aragon.tsp.medisync.repositories.MedicoRepository;
import mx.unam.aragon.tsp.medisync.repositories.PacienteRepository;
import mx.unam.aragon.tsp.medisync.repositories.UsuarioRepository;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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

    @Test
    void suspendeMedicoYCuentaYCancelaSoloSusCitasFuturasProgramadas() {
        Medico medico = new Medico();
        medico.setId("medico-123");
        medico.setUsuarioId("usuario-123");
        Usuario usuario = new Usuario();
        when(medicoRepository.findById(medico.getId())).thenReturn(Optional.of(medico));
        when(usuarioRepository.findById(medico.getUsuarioId())).thenReturn(Optional.of(usuario));
        when(medicoRepository.save(medico)).thenReturn(medico);
        MedicoService medicoService = new MedicoService(
                medicoRepository, usuarioRepository, passwordEncoder, citaService);

        LocalDateTime antesDeSuspender = LocalDateTime.now();
        assertFalse(medicoService.cambiarEstadoMedico(medico.getId(), false).isActivo());
        assertFalse(usuario.isActivo());
        verificarActualizacionDeCitas("medicoId", medico.getId(), antesDeSuspender);

        assertTrue(medicoService.cambiarEstadoMedico(medico.getId(), true).isActivo());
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
