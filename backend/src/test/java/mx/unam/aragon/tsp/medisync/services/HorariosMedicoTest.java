package mx.unam.aragon.tsp.medisync.services;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;

import mx.unam.aragon.tsp.medisync.dtos.MedicoRequestDTO;
import mx.unam.aragon.tsp.medisync.dtos.MedicoResponseDTO;
import mx.unam.aragon.tsp.medisync.models.Cita;
import mx.unam.aragon.tsp.medisync.models.EstadoCita;
import mx.unam.aragon.tsp.medisync.models.HorarioLaboral;
import mx.unam.aragon.tsp.medisync.models.HorarioLaboral.Dia;
import mx.unam.aragon.tsp.medisync.models.Medico;
import mx.unam.aragon.tsp.medisync.models.Usuario;
import mx.unam.aragon.tsp.medisync.repositories.CitaRepository;
import mx.unam.aragon.tsp.medisync.repositories.MedicoRepository;
import mx.unam.aragon.tsp.medisync.repositories.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HorariosMedicoTest {

    @Mock private MedicoRepository medicoRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private CitaRepository citaRepository;
    @Mock private PasswordEncoder passwordEncoder;

    @Test
    void registraJornadaOrdenadaConMultiplesIntervalosInclusoConsecutivos() {
        HorarioLaboral primero = lunes("08:00", "12:00");
        HorarioLaboral segundo = lunes("12:00", "14:00");
        HorarioLaboral domingo = new HorarioLaboral(Dia.DOMINGO, "16:00", "18:00");
        MedicoRequestDTO solicitud = solicitud();
        solicitud.setHorariosLaborales(List.of(domingo, segundo, primero));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocacion -> {
            Usuario guardado = invocacion.getArgument(0);
            guardado.setId("usuario");
            return guardado;
        });
        when(medicoRepository.save(any(Medico.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        MedicoResponseDTO medico = servicio().crearMedico(solicitud);

        assertEquals(List.of(primero, segundo, domingo), medico.getHorariosLaborales());
    }

    @ParameterizedTest
    @CsvSource({"24:00,01:00", "08:60,09:00", "8:00,09:00", "09:00,09:00", "10:00,09:00"})
    void rechazaHorasInvalidasOIntervalosSinDuracionPositiva(String inicio, String fin) {
        assertThrows(IllegalArgumentException.class, () -> lunes(inicio, fin));
    }

    @Test
    void rechazaDiaAusenteYHorariosSuperpuestosAntesDeGuardar() {
        assertThrows(IllegalArgumentException.class, () -> new HorarioLaboral(null, "08:00", "09:00"));
        MedicoRequestDTO solicitud = solicitud();
        solicitud.setHorariosLaborales(List.of(lunes("08:00", "11:00"), lunes("10:00", "12:00")));

        var error = assertThrows(ResponseStatusException.class, () -> servicio().crearMedico(solicitud));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(usuarioRepository, medicoRepository);
    }

    @Test
    void interpretaSoloFormatosAnterioresInequivocosYConservaElTexto() {
        Medico medico = new Medico();
        List<String> anterior = List.of("Sábado 16:00-18:00", "lunes 09:00 - 14:00");
        medico.setHorarios(anterior);

        MedicoResponseDTO resultado = new MedicoResponseDTO(medico, null, null);
        assertEquals(anterior, resultado.getHorarios());
        assertEquals(List.of(lunes("09:00", "14:00"), new HorarioLaboral(Dia.SABADO, "16:00", "18:00")),
                resultado.getHorariosLaborales());

        List<String> ambiguo = List.of("lunes 09:00-14:00", "martes por la tarde");
        medico.setHorarios(ambiguo);
        resultado = new MedicoResponseDTO(medico, null, null);
        assertEquals(ambiguo, resultado.getHorarios());
        assertTrue(resultado.getHorariosLaborales().isEmpty());

        medico.setHorariosLaborales(List.of(lunes("08:00", "09:00")));
        assertEquals(List.of(lunes("08:00", "09:00")), medico.horariosEfectivos());
        assertEquals(ambiguo, medico.getHorarios());
    }

    @Test
    void rechazaCambiarLaJornadaCuandoUnaCitaFuturaQuedariaFuera() {
        Medico medico = medicoActivo();
        MedicoRequestDTO solicitud = solicitud();
        solicitud.setHorariosLaborales(List.of(lunes("08:00", "11:30")));
        Cita cita = citaFuturaAlMediodia();
        simularCitaFutura(cita);

        var error = assertThrows(ResponseStatusException.class,
                () -> servicio().actualizarMedico(medico.getId(), solicitud));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals(EstadoCita.PROGRAMADA, cita.getEstado());
        assertEquals(List.of(lunes("08:00", "13:00")), medico.getHorariosLaborales());
        verify(usuarioRepository, never()).save(any());
        verify(medicoRepository, never()).save(any());
        verify(citaRepository, never()).save(any());
    }

    @Test
    void guardaCambioCompatibleInclusoParaCitaSinDuracionRegistrada() {
        Medico medico = medicoActivo();
        MedicoRequestDTO solicitud = solicitud();
        List<HorarioLaboral> jornada = List.of(lunes("09:00", "12:00"));
        solicitud.setHorariosLaborales(jornada);
        Cita cita = citaFuturaAlMediodia();
        simularCitaFutura(cita);
        when(usuarioRepository.findById(medico.getUsuarioId())).thenReturn(Optional.of(new Usuario()));
        when(medicoRepository.save(medico)).thenReturn(medico);

        assertEquals(jornada, servicio().actualizarMedico(medico.getId(), solicitud).getHorariosLaborales());
        assertEquals(EstadoCita.PROGRAMADA, cita.getEstado());
        verify(citaRepository, never()).save(any());
    }

    private MedicoService servicio() {
        CitaService citas = new CitaService(citaRepository, null, medicoRepository, null, null, null);
        return new MedicoService(medicoRepository, usuarioRepository, passwordEncoder, citas);
    }

    private Medico medicoActivo() {
        Medico medico = new Medico();
        medico.setId("medico");
        medico.setUsuarioId("usuario");
        medico.setHorariosLaborales(List.of(lunes("08:00", "13:00")));
        when(medicoRepository.findByIdAndActivoTrue("medico")).thenReturn(Optional.of(medico));
        return medico;
    }

    private void simularCitaFutura(Cita cita) {
        when(citaRepository.findByMedicoIdAndEstadoAndFechaHoraAfter(
                eq("medico"), eq(EstadoCita.PROGRAMADA), any(LocalDateTime.class))).thenReturn(List.of(cita));
    }

    private Cita citaFuturaAlMediodia() {
        Cita cita = new Cita();
        cita.setFechaHora(LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).atTime(11, 30));
        return cita;
    }

    private MedicoRequestDTO solicitud() {
        MedicoRequestDTO solicitud = new MedicoRequestDTO();
        solicitud.setNombre("Nombre");
        solicitud.setApellidoPaterno("Apellido");
        solicitud.setTelefono("5555555555");
        solicitud.setEspecialidad("Especialidad");
        solicitud.setCedulaProfesional("cedula");
        solicitud.setUsername("usuario");
        solicitud.setCorreo("medico@example.com");
        solicitud.setPassword("password-de-prueba");
        return solicitud;
    }

    private HorarioLaboral lunes(String inicio, String fin) {
        return new HorarioLaboral(Dia.LUNES, inicio, fin);
    }
}
