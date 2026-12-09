package mx.unam.aragon.tsp.medisync.services;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import mx.unam.aragon.tsp.medisync.dtos.UsuarioRequestDto;
import mx.unam.aragon.tsp.medisync.models.Rol;
import mx.unam.aragon.tsp.medisync.models.Usuario;
import mx.unam.aragon.tsp.medisync.repositories.MedicoRepository;
import mx.unam.aragon.tsp.medisync.repositories.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock private UsuarioRepository usuarios;
    @Mock private MedicoRepository medicos;
    @Mock private MedicoService medicoService;
    @Spy private CitaService citaService = new CitaService(null, null, null, null, null, null);
    @Mock private PasswordEncoder passwordEncoder;
    @InjectMocks private UsuarioService servicio;

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = {"ADMIN", "RECEPCIONISTA"})
    void registraUsuariosPermitidosYGuardaElHash(Rol rol) {
        UsuarioRequestDto solicitud = solicitud(rol);
        when(passwordEncoder.encode(solicitud.getPassword())).thenReturn("hash-de-prueba");
        when(usuarios.save(any(Usuario.class))).thenAnswer(invocacion -> {
            Usuario cuenta = invocacion.getArgument(0);
            assertEquals("hash-de-prueba", cuenta.getPasswordHash());
            return cuenta;
        });

        var respuesta = servicio.crearUsuario(solicitud);

        assertEquals(rol, respuesta.getRol());
        assertEquals("ana.perez", respuesta.getUsername());
        assertEquals("ana@example.com", respuesta.getCorreo());
        assertTrue(respuesta.isActivo());
    }

    @Test
    void rechazaNombreDeUsuarioDuplicadoAntesDeGuardar() {
        when(usuarios.findByUsername("ana.perez")).thenReturn(Optional.of(cuenta("otra", Rol.RECEPCIONISTA)));
        verificarError(HttpStatus.CONFLICT, () -> servicio.crearUsuario(solicitud(Rol.ADMIN)));
        verify(usuarios, never()).save(any());
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void rechazaCorreoDuplicadoAntesDeGuardar() {
        when(usuarios.findByCorreo("ana@example.com")).thenReturn(Optional.of(cuenta("otra", Rol.RECEPCIONISTA)));
        verificarError(HttpStatus.CONFLICT, () -> servicio.crearUsuario(solicitud(Rol.ADMIN)));
        verify(usuarios, never()).save(any());
    }

    @Test
    void devuelveConflictoSiMongoDetectaDuplicadoEntreValidacionYEscritura() {
        var solicitud = solicitud(Rol.ADMIN);
        when(passwordEncoder.encode(solicitud.getPassword())).thenReturn("hash");
        when(usuarios.save(any(Usuario.class))).thenThrow(new DuplicateKeyException("duplicado"));
        verificarError(HttpStatus.CONFLICT, () -> servicio.crearUsuario(solicitud));
    }

    @Test
    void rechazaAltaSinRolYDeMedicoSinPerfil() {
        var sinRol = new UsuarioRequestDto();
        verificarError(HttpStatus.BAD_REQUEST, () -> servicio.crearUsuario(sinRol));
        verificarError(HttpStatus.BAD_REQUEST, () -> servicio.crearUsuario(solicitud(Rol.MEDICO)));
        verifyNoInteractions(usuarios, medicos, medicoService, passwordEncoder);
    }

    @Test
    void edicionConservaRolYCredenciales() {
        Usuario cuenta = buscar("recepcion", Rol.RECEPCIONISTA);
        cuenta.setPasswordHash("hash-vigente");
        when(usuarios.save(cuenta)).thenReturn(cuenta);

        var respuesta = servicio.actualizarUsuario(cuenta.getId(), solicitud(Rol.ADMIN));

        assertEquals(Rol.RECEPCIONISTA, respuesta.getRol());
        assertEquals("ana.perez", respuesta.getUsername());
        assertEquals("hash-vigente", cuenta.getPasswordHash());
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void rechazaEdicionGeneralDeUnaCuentaMedica() {
        buscar("medico", Rol.MEDICO);
        verificarError(HttpStatus.BAD_REQUEST, () -> servicio.actualizarUsuario("medico", solicitud(Rol.ADMIN)));
        verify(usuarios, never()).save(any());
    }

    @Test
    void restablecePasswordCodificadoYRevocaLaVersionAnterior() {
        Usuario cuenta = buscar("recepcion", Rol.RECEPCIONISTA);
        cuenta.revocarSesiones();
        String anterior = cuenta.getVersionSesion();
        when(passwordEncoder.encode("password-nueva")).thenReturn("hash-nuevo");
        when(usuarios.save(cuenta)).thenReturn(cuenta);

        servicio.restablecerPassword("recepcion", "password-nueva");

        assertEquals("hash-nuevo", cuenta.getPasswordHash());
        assertNotEquals(anterior, cuenta.getVersionSesion());
        verify(usuarios).save(cuenta);
    }

    @Test
    void rechazaPasswordQueSuperaElLimiteDeBcryptEnBytes() {
        verificarError(HttpStatus.BAD_REQUEST, () -> servicio.restablecerPassword("usuario", "ñ".repeat(37)));
        verifyNoInteractions(usuarios, passwordEncoder);
    }

    @Test
    void suspendeYReactivaCuentaSinRecuperarSesionesAnteriores() {
        buscar("admin", Rol.ADMIN);
        Usuario cuenta = buscar("recepcion", Rol.RECEPCIONISTA);
        when(usuarios.save(cuenta)).thenReturn(cuenta);

        assertFalse(servicio.cambiarEstado("recepcion", false, "admin").isActivo());
        String versionSuspendida = cuenta.getVersionSesion();
        assertTrue(servicio.cambiarEstado("recepcion", true, "admin").isActivo());
        assertNotEquals(versionSuspendida, cuenta.getVersionSesion());
        verify(usuarios, never()).deleteById(cuenta.getId());
    }

    @Test
    void bloqueaLaAutosuspension() {
        Usuario cuenta = buscar("admin", Rol.ADMIN);
        verificarError(HttpStatus.CONFLICT, () -> servicio.cambiarEstado("admin", false, "admin"));
        assertTrue(cuenta.isActivo());
        verify(usuarios, never()).save(any());
    }

    @Test
    void bloqueaSuspensionSiElConteoDetectaUnSoloAdministradorActivo() {
        buscar("actor", Rol.ADMIN);
        Usuario cuenta = buscar("objetivo", Rol.ADMIN);
        when(usuarios.countByRolAndActivoTrue(Rol.ADMIN)).thenReturn(1L);

        verificarError(HttpStatus.CONFLICT, () -> servicio.cambiarEstado("objetivo", false, "actor"));
        assertTrue(cuenta.isActivo());
        verify(usuarios, never()).save(any());
    }

    @Test
    void dosAdministradoresQueIntentanSuspenderseEntreSiDejanUnoActivo() throws Exception {
        Usuario primero = buscar("admin-a", Rol.ADMIN);
        Usuario segundo = buscar("admin-b", Rol.ADMIN);
        List<Usuario> cuentas = List.of(primero, segundo);
        when(usuarios.countByRolAndActivoTrue(Rol.ADMIN)).thenAnswer(
                invocacion -> cuentas.stream().filter(Usuario::isActivo).count());
        when(usuarios.save(any(Usuario.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        CountDownLatch inicio = new CountDownLatch(1);
        try (var ejecutor = Executors.newFixedThreadPool(2)) {
            var a = ejecutor.submit(() -> intentarSuspender(inicio, primero, segundo));
            var b = ejecutor.submit(() -> intentarSuspender(inicio, segundo, primero));
            inicio.countDown();

            List<Integer> resultados = List.of(a.get(5, TimeUnit.SECONDS), b.get(5, TimeUnit.SECONDS));
            assertEquals(List.of(200, 403), resultados.stream().sorted().toList());
            assertEquals(1, cuentas.stream().filter(Usuario::isActivo).count());
        }
    }

    @Test
    void unaCuentaMedicaSinPerfilNoCambiaEstado() {
        buscar("admin", Rol.ADMIN);
        Usuario cuenta = buscar("medico", Rol.MEDICO);

        verificarError(HttpStatus.CONFLICT, () -> servicio.cambiarEstado("medico", false, "admin"));
        assertTrue(cuenta.isActivo());
        verify(usuarios, never()).save(any());
        verifyNoInteractions(medicoService);
    }

    private int intentarSuspender(CountDownLatch inicio, Usuario actor, Usuario objetivo) throws InterruptedException {
        inicio.await();
        try {
            servicio.cambiarEstado(objetivo.getId(), false, actor.getId());
            return 200;
        } catch (ResponseStatusException e) {
            return e.getStatusCode().value();
        }
    }

    private void verificarError(HttpStatus estado, Runnable accion) {
        assertEquals(estado, assertThrows(ResponseStatusException.class, accion::run).getStatusCode());
    }

    private Usuario buscar(String id, Rol rol) {
        Usuario cuenta = cuenta(id, rol);
        when(usuarios.findById(id)).thenReturn(Optional.of(cuenta));
        return cuenta;
    }

    private Usuario cuenta(String id, Rol rol) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setRol(rol);
        return usuario;
    }

    private UsuarioRequestDto solicitud(Rol rol) {
        UsuarioRequestDto dto = new UsuarioRequestDto();
        dto.setRol(rol);
        dto.setUsername("Ana.Perez");
        dto.setCorreo("Ana@Example.com");
        dto.setNombre("Ana");
        dto.setApellidoPaterno("Pérez");
        dto.setFechaNacimiento(LocalDate.of(1990, 1, 1));
        dto.setTelefono("5555555555");
        dto.setPassword("password-de-prueba");
        return dto;
    }
}
