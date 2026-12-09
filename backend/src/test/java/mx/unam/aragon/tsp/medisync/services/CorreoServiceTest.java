package mx.unam.aragon.tsp.medisync.services;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Properties;

import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import mx.unam.aragon.tsp.medisync.models.Cita;
import mx.unam.aragon.tsp.medisync.models.Medico;
import mx.unam.aragon.tsp.medisync.models.Paciente;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CorreoServiceTest {

    @Mock private JavaMailSender mailSender;
    private CorreoService correoService;

    @BeforeEach
    void configurarServicio() {
        correoService = new CorreoService(mailSender, "medisync@example.com");
    }

    @Test
    void confirmacionIncluyeDatosDeCitaEnHtmlYTextoPlanoSinIncluirElExpediente() throws Exception {
        prepararCorreo();
        Cita cita = cita();

        correoService.enviarCorreoConfirmacion(paciente(), medico(), cita);

        MimeMessage mensaje = capturarCorreo();
        verificarDestinatarioUnico(mensaje);
        assertEquals("MediSync | Confirmación de tu cita médica", mensaje.getSubject());
        String texto = parte(mensaje, "text/plain");
        String html = parte(mensaje, "text/html");
        assertNotNull(texto);
        assertNotNull(html);
        for (String esperado : new String[]{"María Núñez López", "José García Díaz", "Cardiología",
                "paciente-123", "cita-123", "Miércoles, 9 de diciembre de 2026", "10:00–10:45 horas", "45 minutos",
                "Programada", "10 minutos antes", "recepción"}) {
            assertTrue(texto.contains(esperado), esperado);
            assertTrue(html.contains(esperado), esperado);
        }

        assertTrue(texto.contains("Revisión <control> & seguimiento"));
        assertTrue(html.contains("Revisión &lt;control&gt; &amp; seguimiento"));
        assertFalse(html.contains("<control>"));
        for (String secretoClinico : new String[]{"alergias privadas", "antecedentes privados", "diagnóstico"}) {
            assertFalse(html.contains(secretoClinico));
            assertFalse(texto.contains(secretoClinico));
        }
    }

    @Test
    void cancelacionUtilizaElHorarioOriginalYOmiteMotivoClinico() throws Exception {
        prepararCorreo();
        Cita cita = cita();
        cita.setDuracionMinutos(null);
        cita.setFechaHora(LocalDateTime.of(2026, 12, 9, 23, 45));

        correoService.enviarCorreoCancelacion(paciente(), medico(), cita);

        MimeMessage mensaje = capturarCorreo();
        verificarDestinatarioUnico(mensaje);
        assertEquals("MediSync | Cancelación de tu cita médica", mensaje.getSubject());
        String texto = parte(mensaje, "text/plain");
        String html = parte(mensaje, "text/html");
        assertNotNull(texto);
        assertNotNull(html);
        for (String esperado : new String[]{"María Núñez López", "José García Díaz", "paciente-123", "cita-123",
                "Miércoles, 9 de diciembre de 2026", "23:45–00:15 horas", "fin al día siguiente",
                "30 minutos", "Cancelada", "Lamentamos las molestias", "recepción"}) {
            assertTrue(texto.contains(esperado), esperado);
            assertTrue(html.contains(esperado), esperado);
        }
        assertTrue(html.contains("#a33c3c"));
        assertFalse(texto.contains("Revisión"));
        assertFalse(html.contains("Revisión"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "sin-arroba", "dos@example.com, otro@example.com", "Grupo: persona@example.com;"})
    void omiteDestinatariosInvalidosOGrupales(String correo) {
        Paciente paciente = paciente();
        paciente.setCorreo(correo);

        correoService.enviarCorreoConfirmacion(paciente, medico(), cita());
        correoService.enviarCorreoCancelacion(paciente, medico(), cita());

        verifyNoInteractions(mailSender);
    }

    private MimeMessage capturarCorreo() throws MessagingException {
        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        MimeMessage mensaje = captor.getValue();
        mensaje.saveChanges();
        return mensaje;
    }

    private String parte(Part parte, String tipo) throws MessagingException, IOException {
        if (parte.isMimeType(tipo)) return (String) parte.getContent();
        if (parte.isMimeType("multipart/*")) {
            Multipart multipart = (Multipart) parte.getContent();
            for (int i = 0; i < multipart.getCount(); i++) {
                String contenido = parte(multipart.getBodyPart(i), tipo);
                if (contenido != null) return contenido;
            }
        }
        return null;
    }

    private void verificarDestinatarioUnico(MimeMessage mensaje) throws Exception {
        assertArrayEquals(new InternetAddress[]{new InternetAddress("paciente@example.com")},
                mensaje.getRecipients(Message.RecipientType.TO));
        assertNull(mensaje.getRecipients(Message.RecipientType.CC));
        assertNull(mensaje.getRecipients(Message.RecipientType.BCC));
    }

    private void prepararCorreo() {
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage(Session.getInstance(new Properties())));
    }

    private Paciente paciente() {
        Paciente paciente = new Paciente();
        paciente.setId("paciente-123");
        paciente.setNombre("María");
        paciente.setApellidoPaterno("Núñez");
        paciente.setApellidoMaterno("López");
        paciente.setCorreo("paciente@example.com");
        paciente.setAlergias("alergias privadas");
        paciente.setAntecedentes("antecedentes privados");
        return paciente;
    }

    private Medico medico() {
        Medico medico = new Medico();
        medico.setId("medico-123");
        medico.setNombre("José");
        medico.setApellidoPaterno("García");
        medico.setApellidoMaterno("Díaz");
        medico.setEspecialidad("Cardiología");
        return medico;
    }

    private Cita cita() {
        Cita cita = new Cita();
        cita.setId("cita-123");
        cita.setPacienteId("paciente-123");
        cita.setMedicoId("medico-123");
        cita.setFechaHora(LocalDateTime.of(2026, 12, 9, 10, 0));
        cita.setDuracionMinutos(45);
        cita.setMotivo("Revisión <control> & seguimiento");
        return cita;
    }
}
