package mx.unam.aragon.tsp.medisync.services;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import mx.unam.aragon.tsp.medisync.models.Consulta;
import mx.unam.aragon.tsp.medisync.models.Medico;
import mx.unam.aragon.tsp.medisync.repositories.ConsultaRepository;
import mx.unam.aragon.tsp.medisync.repositories.MedicoRepository;
import mx.unam.aragon.tsp.medisync.repositories.PacienteRepository;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class ConsultaService {

    private final ConsultaRepository consultaRepository;
    private final MedicoRepository medicoRepository;
    private final PacienteRepository pacienteRepository;

    public ConsultaService(
            ConsultaRepository consultaRepository,
            MedicoRepository medicoRepository,
            PacienteRepository pacienteRepository) {

        this.consultaRepository = consultaRepository;
        this.medicoRepository = medicoRepository;
        this.pacienteRepository = pacienteRepository;
    }

    public Consulta crearConsulta(Consulta consulta, String usuarioId) {

        // Comprobar que se seleccionó un paciente.
        if (consulta.getPacienteId() == null
                || consulta.getPacienteId().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Debe seleccionar un paciente");
        }

        // Comprobar que el paciente existe y está activo.
        pacienteRepository.findByIdAndActivoTrue(consulta.getPacienteId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Paciente no encontrado o suspendido"));

        // Buscar el perfil médico asociado al usuario autenticado.
        Medico medico = medicoRepository.findByUsuarioId(usuarioId)
                .filter(Medico::isActivo)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "No existe un perfil médico activo asociado a la sesión"));

        // Validar la información clínica obligatoria.
        if (consulta.getDiagnostico() == null
                || consulta.getDiagnostico().isBlank()
                || consulta.getTratamiento() == null
                || consulta.getTratamiento().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El diagnóstico y el tratamiento son obligatorios");
        }

        // Evitar que el cliente elija un ID de consulta existente.
        consulta.setId(null);

        // El médico real se obtiene de la sesión, no del formulario.
        consulta.setMedicoId(medico.getId());

        // Fecha de registro generada por el servidor.
        consulta.setFechaConsulta(LocalDateTime.now());

        // Por ahora, no aceptar asociaciones con citas sin validar.
        consulta.setCitaId(null);

        consulta.setDiagnostico(consulta.getDiagnostico().trim());
        consulta.setTratamiento(consulta.getTratamiento().trim());

        if (consulta.getNotasMedicas() != null) {
            consulta.setNotasMedicas(consulta.getNotasMedicas().trim());
        }

        return consultaRepository.save(consulta);
    }

    public List<Consulta> obtenerHistorialPorPaciente(String pacienteId) {
        List<Consulta> historial =
                consultaRepository.findByPacienteId(pacienteId);

        for (Consulta consulta : historial) {
            if (consulta.getMedicoId() != null) {
                 medicoRepository.findById(consulta.getMedicoId())
                       .ifPresent(medico -> {
                           String nombreCompleto = Stream.of(
                                   medico.getNombre(),
                                   medico.getApellidoPaterno(),
                                   medico.getApellidoMaterno()
                           )
                           .filter(Objects::nonNull)
                           .filter(nombre -> !nombre.isBlank())
                           .collect(Collectors.joining(" "));

                           consulta.setMedicoNombre(nombreCompleto);
                      });
            }
        }

        return historial;
  }

    public Optional<Consulta> obtenerConsultaPorId(String id) {
        return consultaRepository.findById(id);
    }
}