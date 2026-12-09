package mx.unam.aragon.tsp.medisync.services;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import mx.unam.aragon.tsp.medisync.dtos.MedicoRequestDTO;
import mx.unam.aragon.tsp.medisync.dtos.MedicoResponseDTO;
import mx.unam.aragon.tsp.medisync.models.HorarioLaboral;
import mx.unam.aragon.tsp.medisync.models.Cita;
import mx.unam.aragon.tsp.medisync.models.Medico;
import mx.unam.aragon.tsp.medisync.models.Rol;
import mx.unam.aragon.tsp.medisync.models.Usuario;
import mx.unam.aragon.tsp.medisync.repositories.MedicoRepository;
import mx.unam.aragon.tsp.medisync.repositories.UsuarioRepository;

@Service
public class MedicoService {

    private final MedicoRepository medicoRepository;
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final CitaService citaService;

    public MedicoService(MedicoRepository medicoRepository,
                         UsuarioRepository usuarioRepository,
                         PasswordEncoder passwordEncoder,
                         CitaService citaService) {
        this.medicoRepository = medicoRepository;
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.citaService = citaService;
    }

    public MedicoResponseDTO crearMedico(MedicoRequestDTO dto) {
        if (dto.getPassword() == null || dto.getPassword().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña inicial es obligatoria al registrar un médico");
        }

        List<HorarioLaboral> horarios = leerHorarios(dto);
        String usernameLimpio = dto.getUsername().trim().toLowerCase(Locale.ROOT);
        String correoLimpio = dto.getCorreo().trim().toLowerCase(Locale.ROOT);
        String cedulaLimpia = dto.getCedulaProfesional().trim();

        if (usuarioRepository.existsByUsername(usernameLimpio)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El nombre de usuario ya está en uso");
        }

        if (usuarioRepository.existsByCorreo(correoLimpio)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un usuario registrado con ese correo electrónico");
        }

        if (medicoRepository.existsByCedulaProfesional(cedulaLimpia)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un médico registrado con esa cédula profesional");
        }

        String apellidoMat = dto.getApellidoMaterno() != null ? dto.getApellidoMaterno().trim() : "";

        Usuario usuario = new Usuario();
        usuario.setUsername(usernameLimpio);
        usuario.setNombre(dto.getNombre().trim());
        usuario.setApellidoPaterno(dto.getApellidoPaterno().trim());
        usuario.setApellidoMaterno(apellidoMat.isEmpty() ? null : apellidoMat);
        usuario.setFechaNacimiento(dto.getFechaNacimiento());
        usuario.setCorreo(correoLimpio);
        usuario.setPasswordHash(passwordEncoder.encode(dto.getPassword()));
        usuario.setTelefono(dto.getTelefono().trim());
        usuario.setRol(Rol.MEDICO);
        usuario.setActivo(true);
        usuario.setCreatedAt(LocalDateTime.now());

        Usuario usuarioGuardado = usuarioRepository.save(usuario);

        Medico medico = new Medico();
        medico.setUsuarioId(usuarioGuardado.getId());
        medico.setNombre(dto.getNombre().trim());
        medico.setApellidoPaterno(dto.getApellidoPaterno().trim());
        medico.setApellidoMaterno(apellidoMat.isEmpty() ? null : apellidoMat);
        medico.setTelefono(dto.getTelefono().trim());
        medico.setEspecialidad(dto.getEspecialidad().trim());
        medico.setCedulaProfesional(cedulaLimpia);
        medico.setHorarios(dto.getHorarios());
        medico.setHorariosLaborales(horarios == null ? List.of() : horarios);
        medico.setActivo(true);

        Medico medicoGuardado = medicoRepository.save(medico);

        return new MedicoResponseDTO(medicoGuardado, usuarioGuardado.getUsername(), usuarioGuardado.getCorreo());
    }

    public List<MedicoResponseDTO> listarMedicos(String especialidad) {
        List<Medico> medicos = (especialidad != null && !especialidad.isBlank())
                ? medicoRepository.findByActivoTrueAndEspecialidadIgnoreCase(especialidad.trim())
                : medicoRepository.findByActivoTrue();

        return medicos.stream()
                .map(medico -> {
                    Usuario usuario = usuarioRepository.findById(medico.getUsuarioId()).orElse(null);
                    String username = usuario != null ? usuario.getUsername() : null;
                    String correo = usuario != null ? usuario.getCorreo() : null;
                    return new MedicoResponseDTO(medico, username, correo);
                })
                .collect(Collectors.toList());
    }

    public MedicoResponseDTO buscarMedicoPorId(String id) {
        Medico medico = medicoRepository.findByIdAndActivoTrue(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Médico no encontrado"));

        Usuario usuario = usuarioRepository.findById(medico.getUsuarioId()).orElse(null);
        String username = usuario != null ? usuario.getUsername() : null;
        String correo = usuario != null ? usuario.getCorreo() : null;

        return new MedicoResponseDTO(medico, username, correo);
    }

    public MedicoResponseDTO actualizarMedico(String id, MedicoRequestDTO dto) {
        synchronized (citaService) {
            Medico medico = medicoRepository.findByIdAndActivoTrue(id)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Médico no encontrado"));

            List<HorarioLaboral> horarios = leerHorarios(dto);
            if (horarios != null && !horarios.equals(medico.horariosEfectivos())) {
                citaService.verificarCambioDeHorario(id, horarios);
            }

            Usuario usuario = usuarioRepository.findById(medico.getUsuarioId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cuenta de usuario asociada no encontrada"));

            String usernameLimpio = dto.getUsername().trim().toLowerCase(Locale.ROOT);
            String correoLimpio = dto.getCorreo().trim().toLowerCase(Locale.ROOT);
            String cedulaLimpia = dto.getCedulaProfesional().trim();

            usuarioRepository.findByUsername(usernameLimpio).ifPresent(existente -> {
                if (!existente.getId().equals(usuario.getId())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "El nombre de usuario ya está en uso por otra cuenta");
                }
            });

            usuarioRepository.findByCorreo(correoLimpio).ifPresent(existente -> {
                if (!existente.getId().equals(usuario.getId())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "El correo electrónico ya está en uso por otro usuario");
                }
            });

            medicoRepository.findByCedulaProfesional(cedulaLimpia).ifPresent(existente -> {
                if (!existente.getId().equals(medico.getId())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "La cédula profesional ya está registrada con otro médico");
                }
            });

            String apellidoMat = dto.getApellidoMaterno() != null ? dto.getApellidoMaterno().trim() : "";

            usuario.setUsername(usernameLimpio);
            usuario.setNombre(dto.getNombre().trim());
            usuario.setApellidoPaterno(dto.getApellidoPaterno().trim());
            usuario.setApellidoMaterno(apellidoMat.isEmpty() ? null : apellidoMat);
            if (dto.getFechaNacimiento() != null) {
                usuario.setFechaNacimiento(dto.getFechaNacimiento());
            }
            usuario.setCorreo(correoLimpio);
            usuario.setTelefono(dto.getTelefono().trim());
            if (dto.getPassword() != null && !dto.getPassword().isBlank()) {
                usuario.cambiarPasswordHash(passwordEncoder.encode(dto.getPassword()));
            }
            usuarioRepository.save(usuario);

            medico.setNombre(dto.getNombre().trim());
            medico.setApellidoPaterno(dto.getApellidoPaterno().trim());
            medico.setApellidoMaterno(apellidoMat.isEmpty() ? null : apellidoMat);
            medico.setTelefono(dto.getTelefono().trim());
            medico.setEspecialidad(dto.getEspecialidad().trim());
            medico.setCedulaProfesional(cedulaLimpia);
            if (horarios != null) {
                medico.setHorariosLaborales(horarios);
            }
            Medico actualizado = medicoRepository.save(medico);

            return new MedicoResponseDTO(actualizado, usuario.getUsername(), usuario.getCorreo());
        }
    }

    private static List<HorarioLaboral> leerHorarios(MedicoRequestDTO dto) {
        try {
            if (dto.getHorariosLaborales() != null) {
                return HorarioLaboral.ordenarYValidar(dto.getHorariosLaborales());
            }
            return dto.getHorarios() == null ? null : HorarioLaboral.convertir(dto.getHorarios());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        }
    }

    public List<MedicoResponseDTO> listarTodosMedicos() {
        return medicoRepository.findAll()
                .stream()
                .map(medico -> {
                    Usuario usuario = usuarioRepository
                            .findById(medico.getUsuarioId())
                            .orElse(null);

                    return new MedicoResponseDTO(
                            medico,
                            usuario != null ? usuario.getUsername() : null,
                            usuario != null ? usuario.getCorreo() : null
                    );
                })
                .toList();
    }

    public MedicoResponseDTO cambiarEstadoMedico(
            String id, boolean activo) {
        return citaService.conNotificacionesDeCancelacion(canceladas -> cambiarEstadoMedico(id, activo, canceladas));
    }

    MedicoResponseDTO cambiarEstadoMedico(String id, boolean activo, List<Cita> canceladas) {
        Medico medico = medicoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Médico no encontrado"));

        Usuario usuario = usuarioRepository
                .findById(medico.getUsuarioId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Cuenta de usuario asociada no encontrada"));

        medico.setActivo(activo);
        if (usuario.isActivo() != activo) {
            usuario.revocarSesiones();
        }
        usuario.setActivo(activo);

        Medico actualizado;
        try {
            usuarioRepository.save(usuario);
            actualizado = medicoRepository.save(medico);
        } catch (DataAccessException e) {
            // Una escritura puede haber llegado a MongoDB antes de que se interrumpiera la respuesta.
            try {
                medicoRepository.findById(id).ifPresent(perfil -> {
                    usuario.setActivo(perfil.isActivo());
                    usuarioRepository.save(usuario);
                });
            } catch (DataAccessException errorSincronizacion) {
                e.addSuppressed(errorSincronizacion);
            }
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "No se pudo confirmar el cambio de estado del médico y su cuenta", e);
        }

        if (!activo) {
            citaService.cancelarCitasFuturasDeMedico(id, canceladas);
        }

        return new MedicoResponseDTO(
                actualizado,
                usuario.getUsername(),
                usuario.getCorreo()
        );
    }
}