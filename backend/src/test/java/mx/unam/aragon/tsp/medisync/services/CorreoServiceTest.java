package mx.unam.aragon.tsp.medisync.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class CorreoServiceTest {

    @Mock
    private JavaMailSender mailSender;

    @InjectMocks
    private CorreoService correoService;

    @Test
    void confirmacionContieneLaFechaYHoraSinDatosClinicosNiIds() {
        String fechaHora = "2026-12-04T10:00";

        correoService.enviarCorreoConfirmacion("paciente@example.com", fechaHora);

        ArgumentCaptor<SimpleMailMessage> messageCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(messageCaptor.capture());
        SimpleMailMessage message = messageCaptor.getValue();

        assertArrayEquals(new String[]{"paciente@example.com"}, message.getTo());
        assertTrue(message.getText().contains(fechaHora));
        assertFalse(message.getText().contains("paciente-123"));
        assertFalse(message.getText().contains("cita-123"));
        assertFalse(message.getText().contains("motivo"));
        assertFalse(message.getText().contains("diagnóstico"));
    }
}
