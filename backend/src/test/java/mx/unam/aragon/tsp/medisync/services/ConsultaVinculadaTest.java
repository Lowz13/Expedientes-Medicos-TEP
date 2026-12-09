package mx.unam.aragon.tsp.medisync.services;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.mongodb.client.result.UpdateResult;
import mx.unam.aragon.tsp.medisync.models.Cita;
import mx.unam.aragon.tsp.medisync.models.Consulta;
import mx.unam.aragon.tsp.medisync.models.EstadoCita;
import mx.unam.aragon.tsp.medisync.models.Medico;
import mx.unam.aragon.tsp.medisync.models.Paciente;
import mx.unam.aragon.tsp.medisync.repositories.CitaRepository;
import mx.unam.aragon.tsp.medisync.repositories.ConsultaRepository;
import mx.unam.aragon.tsp.medisync.repositories.MedicoRepository;
import mx.unam.aragon.tsp.medisync.repositories.PacienteRepository;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.UpdateDefinition;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConsultaVinculadaTest {

    private static final LocalDateTime INICIO = LocalDateTime.of(2020, 6, 15, 10, 0);

    @Mock private ConsultaRepository consultas;
    @Mock private CitaRepository citas;
    @Mock private MedicoRepository medicos;
    @Mock private PacienteRepository pacientes;
    @Mock private MongoTemplate mongoTemplate;
    @Mock private CorreoService correo;

    private ConsultaService servicio;
    private CitaService citaService;

    @BeforeEach
    void prepararServicio() {
        citaService = new CitaService(citas, correo, medicos, pacientes, mongoTemplate, consultas);
        servicio = new ConsultaService(consultas, medicos, pacientes, citaService);
    }

    @Test
    void guardaVinculoYCambiaSoloElEstadoDeLaCita() {
        Cita cita = citaProgramada();
        prepararCita(cita);
        pacienteActivo();
        Consulta solicitud = consulta("cita", "paciente");
        when(consultas.save(solicitud)).thenReturn(solicitud);
        confirmarCierre(cita);

        assertSame(solicitud, servicio.crearConsulta(solicitud, "usuario"));
        assertEquals("cita", solicitud.getCitaId());
        assertEquals("medico", solicitud.getMedicoId());
        assertEquals("Diagnóstico", solicitud.getDiagnostico());
        assertEquals(EstadoCita.ATENDIDA, cita.getEstado());
        assertEquals(INICIO, cita.getFechaHora());
        assertEquals(45, cita.getDuracionMinutos());
        assertEquals("Seguimiento", cita.getMotivo());

        var orden = inOrder(consultas, mongoTemplate);
        orden.verify(consultas).save(solicitud);
        orden.verify(mongoTemplate).updateFirst(any(Query.class), any(UpdateDefinition.class), eq(Cita.class));
        verifyNoInteractions(correo);
    }

    @Test
    void guardaConsultasIndependientesSinCambiarCitas() {
        medicoActivo();
        pacienteActivo();
        when(consultas.save(any(Consulta.class))).thenAnswer(captura -> captura.getArgument(0));

        assertNull(servicio.crearConsulta(consulta(null, "paciente"), "usuario").getCitaId());
        assertNull(servicio.crearConsulta(consulta(null, "paciente"), "usuario").getCitaId());

        verify(consultas, times(2)).save(any(Consulta.class));
        verifyNoInteractions(citas, mongoTemplate, correo);
    }

    @Test
    void rechazaCitaInexistente() {
        medicoActivo();
        comprobarRechazo(HttpStatus.NOT_FOUND, consulta("inexistente", "paciente"));
    }

    @Test
    void rechazaCitaDeOtroMedicoAunqueElFormularioIndiqueSuId() {
        Cita cita = citaProgramada();
        cita.setMedicoId("otro-medico");
        prepararCita(cita);
        Consulta solicitud = consulta("cita", "paciente");
        solicitud.setMedicoId("otro-medico");
        comprobarRechazo(HttpStatus.FORBIDDEN, solicitud);
    }

    @Test
    void rechazaPacienteNoCorrespondiente() {
        prepararCita(citaProgramada());
        comprobarRechazo(HttpStatus.BAD_REQUEST, consulta("cita", "otro-paciente"));
    }

    @Test
    void rechazaPacienteSuspendido() {
        prepararCita(citaProgramada());
        when(pacientes.findByIdAndActivoTrue("paciente")).thenReturn(Optional.empty());
        comprobarRechazo(HttpStatus.BAD_REQUEST, consulta("cita", "paciente"));
    }

    @Test
    void rechazaMedicoSuspendido() {
        Medico medico = new Medico();
        medico.setActivo(false);
        when(medicos.findByUsuarioId("usuario")).thenReturn(Optional.of(medico));
        comprobarRechazo(HttpStatus.FORBIDDEN, consulta("cita", "paciente"));
    }

    @Test
    void rechazaCitasFuturas() {
        Cita cita = citaProgramada();
        cita.setFechaHora(LocalDateTime.of(2999, 6, 15, 10, 0));
        prepararCita(cita);
        comprobarRechazo(HttpStatus.BAD_REQUEST, consulta("cita", "paciente"));
    }

    @ParameterizedTest
    @EnumSource(value = EstadoCita.class, names = {"CANCELADA", "ATENDIDA"})
    void rechazaCitasCerradas(EstadoCita estado) {
        Cita cita = citaProgramada();
        cita.setEstado(estado);
        prepararCita(cita);
        comprobarRechazo(HttpStatus.CONFLICT, consulta("cita", "paciente"));
    }

    @Test
    void devuelveConflictoCuandoElIndiceImpideUnaConsultaDuplicada() {
        prepararCita(citaProgramada());
        pacienteActivo();
        when(consultas.save(any(Consulta.class))).thenThrow(new DuplicateKeyException("duplicado"));

        var error = assertThrows(ResponseStatusException.class,
                () -> servicio.crearConsulta(consulta("cita", "paciente"), "usuario"));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verifyNoInteractions(mongoTemplate);
    }

    @Test
    void siFallaElRegistroNoIntentaCerrarLaCita() {
        Cita cita = citaProgramada();
        prepararCita(cita);
        pacienteActivo();
        when(consultas.save(any(Consulta.class))).thenThrow(new DataAccessResourceFailureException("sin conexión"));

        var error = assertThrows(ResponseStatusException.class,
                () -> servicio.crearConsulta(consulta("cita", "paciente"), "usuario"));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
        assertEquals(EstadoCita.PROGRAMADA, cita.getEstado());
        verifyNoInteractions(mongoTemplate, correo);
    }

    @Test
    void recuperaUnCierreFallidoSinRegistrarNiEliminarOtraConsulta() {
        Cita cita = citaProgramada();
        prepararCita(cita);
        pacienteActivo();
        Consulta solicitud = consulta("cita", "paciente");
        when(consultas.findByCitaId("cita")).thenReturn(Optional.empty(), Optional.of(solicitud));
        when(consultas.save(solicitud)).thenReturn(solicitud);
        when(mongoTemplate.updateFirst(any(Query.class), any(UpdateDefinition.class), eq(Cita.class)))
                .thenThrow(new DataAccessResourceFailureException("sin conexión"))
                .thenAnswer(captura -> aplicarCierre(cita, captura.getArgument(0), captura.getArgument(1)));

        var error = assertThrows(ResponseStatusException.class, () -> servicio.crearConsulta(solicitud, "usuario"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
        assertEquals(EstadoCita.PROGRAMADA, cita.getEstado());
        assertSame(solicitud, servicio.crearConsulta(consulta("cita", "paciente"), "usuario"));
        assertEquals(EstadoCita.ATENDIDA, cita.getEstado());

        verify(consultas, times(1)).save(any(Consulta.class));
        verify(consultas, never()).delete(any(Consulta.class));
        verifyNoInteractions(correo);
    }

    @Test
    void recuperaElCierreEnOtraSesionSinDatosDelFormularioYEsIdempotente() {
        Cita cita = citaProgramada();
        prepararCita(cita);
        pacienteActivo();
        Consulta guardada = consulta("cita", "paciente");
        when(consultas.findByCitaId("cita")).thenReturn(Optional.empty(), Optional.of(guardada));
        when(consultas.save(guardada)).thenReturn(guardada);
        when(mongoTemplate.updateFirst(any(Query.class), any(UpdateDefinition.class), eq(Cita.class)))
                .thenThrow(new DataAccessResourceFailureException("sin conexión"))
                .thenAnswer(captura -> aplicarCierre(cita, captura.getArgument(0), captura.getArgument(1)));

        var error = assertThrows(ResponseStatusException.class, () -> servicio.crearConsulta(guardada, "usuario"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.getStatusCode());
        assertEquals(EstadoCita.PROGRAMADA, cita.getEstado());
        when(consultas.existsByCitaId("cita")).thenReturn(true);
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> citaService.cancelarCita("cita")).getStatusCode());

        ConsultaService otraSesion = new ConsultaService(consultas, medicos, pacientes, citaService);
        otraSesion.recuperarCierre("cita", "usuario");
        otraSesion.recuperarCierre("cita", "usuario");

        assertEquals(EstadoCita.ATENDIDA, cita.getEstado());
        assertEquals("Diagnóstico", guardada.getDiagnostico());
        assertEquals("Tratamiento", guardada.getTratamiento());
        assertEquals("Notas", guardada.getNotasMedicas());
        verify(consultas, times(1)).save(any(Consulta.class));
        verify(consultas, never()).delete(any(Consulta.class));
        verify(mongoTemplate, times(2)).updateFirst(any(Query.class), any(UpdateDefinition.class), eq(Cita.class));
        verifyNoInteractions(correo);
    }

    @Test
    void recuperarCierreRequiereQueLaConsultaSeaDelMedicoYPacienteCorrespondientes() {
        prepararCita(citaProgramada());
        Consulta guardada = consulta("cita", "otro-paciente");
        when(consultas.findByCitaId("cita")).thenReturn(Optional.of(guardada));

        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ResponseStatusException.class,
                () -> servicio.recuperarCierre("cita", "usuario")).getStatusCode());
        guardada.setMedicoId("medico");
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> servicio.recuperarCierre("cita", "usuario")).getStatusCode());
        verifyNoInteractions(mongoTemplate, correo);
    }

    @Test
    void recuperarCierreConPacienteSuspendidoNoCambiaLaCita() {
        Cita cita = citaProgramada();
        prepararCita(cita);
        Consulta guardada = consulta("cita", "paciente");
        guardada.setMedicoId("medico");
        when(consultas.findByCitaId("cita")).thenReturn(Optional.of(guardada));

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> servicio.recuperarCierre("cita", "usuario")).getStatusCode());
        assertEquals(EstadoCita.PROGRAMADA, cita.getEstado());
        verifyNoInteractions(mongoTemplate, correo);
    }

    @Test
    void unReintentoDistintoDevuelveConflictoYConservaLaConsultaGuardada() {
        prepararCita(citaProgramada());
        pacienteActivo();
        Consulta guardada = consulta("cita", "paciente");
        guardada.setMedicoId("medico");
        guardada.setDiagnostico("Datos originales");
        when(consultas.findByCitaId("cita")).thenReturn(Optional.of(guardada));

        comprobarRechazo(HttpStatus.CONFLICT, consulta("cita", "paciente"));
        assertEquals("Datos originales", guardada.getDiagnostico());
    }

    @Test
    void dosSolicitudesConcurrentesSoloCreanUnaConsulta() throws Exception {
        Cita cita = citaProgramada();
        prepararCita(cita);
        pacienteActivo();
        when(consultas.save(any(Consulta.class))).thenAnswer(captura -> captura.getArgument(0));
        confirmarCierre(cita);

        CountDownLatch inicio = new CountDownLatch(1);
        try (var ejecutor = Executors.newFixedThreadPool(2)) {
            var primera = ejecutor.submit(() -> intentarRegistro(inicio));
            var segunda = ejecutor.submit(() -> intentarRegistro(inicio));
            inicio.countDown();
            assertEquals(List.of(201, 409), List.of(
                    primera.get(5, TimeUnit.SECONDS), segunda.get(5, TimeUnit.SECONDS)).stream().sorted().toList());
        }
        verify(consultas, times(1)).save(any(Consulta.class));
    }

    @Test
    void unaCancelacionConcurrenteEsperaElCierreYRechazaLaCitaAtendida() throws Exception {
        Cita cita = citaProgramada();
        prepararCita(cita);
        pacienteActivo();
        CountDownLatch guardando = new CountDownLatch(1);
        CountDownLatch cancelar = new CountDownLatch(1);
        when(consultas.save(any(Consulta.class))).thenAnswer(captura -> {
            guardando.countDown();
            assertTrue(cancelar.await(5, TimeUnit.SECONDS));
            return captura.getArgument(0);
        });
        confirmarCierre(cita);

        try (var ejecutor = Executors.newFixedThreadPool(2)) {
            var registro = ejecutor.submit(() -> servicio.crearConsulta(consulta("cita", "paciente"), "usuario"));
            assertTrue(guardando.await(5, TimeUnit.SECONDS));
            var cancelacion = ejecutor.submit(() -> {
                cancelar.countDown();
                return assertThrows(ResponseStatusException.class, () -> citaService.cancelarCita("cita"))
                        .getStatusCode();
            });

            assertEquals("cita", registro.get(5, TimeUnit.SECONDS).getCitaId());
            assertEquals(HttpStatus.CONFLICT, cancelacion.get(5, TimeUnit.SECONDS));
        }

        assertEquals(EstadoCita.ATENDIDA, cita.getEstado());
        verify(mongoTemplate, never()).findAndModify(any(Query.class), any(UpdateDefinition.class), eq(Cita.class));
        verifyNoInteractions(correo);
    }

    private int intentarRegistro(CountDownLatch inicio) throws InterruptedException {
        inicio.await();
        try {
            servicio.crearConsulta(consulta("cita", "paciente"), "usuario");
            return 201;
        } catch (ResponseStatusException error) {
            return error.getStatusCode().value();
        }
    }

    private void confirmarCierre(Cita cita) {
        when(mongoTemplate.updateFirst(any(Query.class), any(UpdateDefinition.class), eq(Cita.class)))
                .thenAnswer(captura -> aplicarCierre(cita, captura.getArgument(0), captura.getArgument(1)));
    }

    private UpdateResult aplicarCierre(Cita cita, Query filtro, UpdateDefinition actualizacion) {
        assertEquals(new Document("id", "cita").append("estado", EstadoCita.PROGRAMADA)
                .append("medicoId", "medico").append("pacienteId", "paciente"), filtro.getQueryObject());
        assertEquals(new Document("$set", new Document("estado", EstadoCita.ATENDIDA)), actualizacion.getUpdateObject());
        cita.setEstado(EstadoCita.ATENDIDA);
        return UpdateResult.acknowledged(1, 1L, null);
    }

    private void comprobarRechazo(HttpStatus codigo, Consulta consulta) {
        var error = assertThrows(ResponseStatusException.class, () -> servicio.crearConsulta(consulta, "usuario"));
        assertEquals(codigo, error.getStatusCode());
        verify(consultas, never()).save(any(Consulta.class));
        verifyNoInteractions(mongoTemplate, correo);
    }

    private void prepararCita(Cita cita) {
        medicoActivo();
        when(citas.findById(cita.getId())).thenReturn(Optional.of(cita));
    }

    private void medicoActivo() {
        Medico medico = new Medico();
        medico.setId("medico");
        when(medicos.findByUsuarioId("usuario")).thenReturn(Optional.of(medico));
    }

    private void pacienteActivo() {
        when(pacientes.findByIdAndActivoTrue("paciente")).thenReturn(Optional.of(new Paciente()));
    }

    private Cita citaProgramada() {
        Cita cita = new Cita();
        cita.setId("cita");
        cita.setMedicoId("medico");
        cita.setPacienteId("paciente");
        cita.setFechaHora(INICIO);
        cita.setDuracionMinutos(45);
        cita.setMotivo("Seguimiento");
        return cita;
    }

    private Consulta consulta(String citaId, String pacienteId) {
        return new Consulta(pacienteId, "id-enviado", citaId, null, " Diagnóstico ", " Tratamiento ", "Notas");
    }
}
