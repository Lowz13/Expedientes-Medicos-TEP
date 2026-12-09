package mx.unam.aragon.tsp.medisync.services;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import mx.unam.aragon.tsp.medisync.dtos.UsuarioDatosDto;
import mx.unam.aragon.tsp.medisync.dtos.UsuarioRequestDto;
import mx.unam.aragon.tsp.medisync.dtos.UsuarioResponseDto;
import mx.unam.aragon.tsp.medisync.models.Medico;
import mx.unam.aragon.tsp.medisync.models.Rol;
import mx.unam.aragon.tsp.medisync.models.Usuario;
import mx.unam.aragon.tsp.medisync.repositories.MedicoRepository;
import mx.unam.aragon.tsp.medisync.repositories.UsuarioRepository;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final MedicoRepository medicoRepository;
    private final MedicoService medicoService;
    private final CitaService citaService;
    private final PasswordEncoder passwordEncoder;

    public UsuarioService(UsuarioRepository usuarioRepository, MedicoRepository medicoRepository,
                          MedicoService medicoService, CitaService citaService, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.medicoRepository = medicoRepository;
        this.medicoService = medicoService;
        this.citaService = citaService;
        this.passwordEncoder = passwordEncoder;
    }

    public List<UsuarioResponseDto> listarUsuarios(boolean incluirSuspendidos) {
        List<Usuario> usuarios = incluirSuspendidos ? usuarioRepository.findAll() : usuarioRepository.findByActivoTrue();
        return usuarios.stream().map(UsuarioResponseDto::new).toList();
    }

    public UsuarioResponseDto consultarUsuario(String id) {
        return new UsuarioResponseDto(buscarUsuario(id));
    }

    public UsuarioResponseDto crearUsuario(UsuarioRequestDto dto) {
        if (dto.getRol() != Rol.ADMIN && dto.getRol() != Rol.RECEPCIONISTA) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Selecciona ADMIN o RECEPCIONISTA. Las cuentas médicas se registran desde Médicos");
        }

        Usuario usuario = new Usuario();
        aplicarDatos(usuario, dto);
        usuario.setRol(dto.getRol());
        usuario.setPasswordHash(codificarPassword(dto.getPassword()));
        return guardar(usuario);
    }

    public UsuarioResponseDto actualizarUsuario(String id, UsuarioDatosDto dto) {
        synchronized (citaService) {
            Usuario usuario = buscarUsuario(id);
            if (usuario.getRol() == Rol.MEDICO) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Edita las cuentas médicas desde Médicos");
            }
            aplicarDatos(usuario, dto);
            return guardar(usuario);
        }
    }

    public void restablecerPassword(String id, String password) {
        String hash = codificarPassword(password);
        // Médicos usa el mismo monitor al editar o suspender una cuenta asociada.
        synchronized (citaService) {
            Usuario usuario = buscarUsuario(id);
            usuario.cambiarPasswordHash(hash);
            guardar(usuario);
        }
    }

    public UsuarioResponseDto cambiarEstado(String id, boolean activo, String administradorId) {
        return citaService.conNotificacionesDeCancelacion(canceladas -> {
            boolean administradorActivo = usuarioRepository.findById(administradorId)
                    .filter(Usuario::isActivo)
                    .filter(usuario -> usuario.getRol() == Rol.ADMIN)
                    .isPresent();
            if (!administradorActivo) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Se requiere un administrador activo");
            }

            Usuario usuario = buscarUsuario(id);
            if (!activo && id.equals(administradorId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "No puedes suspender tu propia cuenta");
            }
            if (!activo && usuario.isActivo() && usuario.getRol() == Rol.ADMIN
                    && usuarioRepository.countByRolAndActivoTrue(Rol.ADMIN) <= 1) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Debe permanecer al menos un administrador activo");
            }

            if (usuario.getRol() == Rol.MEDICO) {
                Medico medico = medicoRepository.findByUsuarioId(id)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                                "La cuenta médica no tiene un perfil profesional asociado"));
                medicoService.cambiarEstadoMedico(medico.getId(), activo, canceladas);
                return consultarUsuario(id);
            }

            if (usuario.isActivo() == activo) return new UsuarioResponseDto(usuario);
            usuario.setActivo(activo);
            usuario.revocarSesiones();
            return guardar(usuario);
        });
    }

    private Usuario buscarUsuario(String id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
    }

    private void aplicarDatos(Usuario usuario, UsuarioDatosDto dto) {
        String username = dto.getUsername().trim().toLowerCase(Locale.ROOT);
        String correo = dto.getCorreo().trim().toLowerCase(Locale.ROOT);
        if (usuarioRepository.findByUsername(username)
                .filter(otro -> usuario.getId() == null || !Objects.equals(otro.getId(), usuario.getId())).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El nombre de usuario ya está en uso");
        }
        if (usuarioRepository.findByCorreo(correo)
                .filter(otro -> usuario.getId() == null || !Objects.equals(otro.getId(), usuario.getId())).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El correo electrónico ya está registrado");
        }

        usuario.setUsername(username);
        usuario.setNombre(dto.getNombre().trim());
        usuario.setApellidoPaterno(dto.getApellidoPaterno().trim());
        usuario.setApellidoMaterno(dto.getApellidoMaterno() == null ? null : dto.getApellidoMaterno().trim());
        usuario.setFechaNacimiento(dto.getFechaNacimiento());
        usuario.setCorreo(correo);
        usuario.setTelefono(dto.getTelefono().trim());
    }

    private String codificarPassword(String password) {
        if (password == null || password.isBlank() || password.length() < 8
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La contraseña debe tener al menos 8 caracteres y ocupar como máximo 72 bytes");
        }
        return passwordEncoder.encode(password);
    }

    private UsuarioResponseDto guardar(Usuario usuario) {
        try {
            return new UsuarioResponseDto(usuarioRepository.save(usuario));
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El usuario o correo electrónico ya está en uso", e);
        }
    }
}
