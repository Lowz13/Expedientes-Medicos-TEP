package mx.unam.aragon.tsp.medisync.services;

import java.nio.charset.StandardCharsets;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import mx.unam.aragon.tsp.medisync.models.Cita;
import mx.unam.aragon.tsp.medisync.models.Medico;
import mx.unam.aragon.tsp.medisync.models.Paciente;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class CorreoService {

    private final JavaMailSender mailSender;
    private final String remitente;

    public CorreoService(JavaMailSender mailSender, @Value("${spring.mail.username}") String remitente) {
        this.mailSender = mailSender;
        this.remitente = remitente;
    }

    public void enviarCorreoConfirmacion(Paciente paciente, Medico medico, Cita cita) {
        InternetAddress destinatario = validarDestinatario(paciente.getCorreo());
        if (destinatario != null) enviar(destinatario, PlantillasCorreoCita.confirmacion(paciente, medico, cita));
    }

    public void enviarCorreoCancelacion(Paciente paciente, Medico medico, Cita cita) {
        InternetAddress destinatario = validarDestinatario(paciente.getCorreo());
        if (destinatario != null) enviar(destinatario, PlantillasCorreoCita.cancelacion(paciente, medico, cita));
    }

    private InternetAddress validarDestinatario(String correo) {
        if (correo == null || correo.isBlank()) return null;
        String direccion = correo.trim();
        try {
            InternetAddress destinatario = new InternetAddress(direccion, true);
            destinatario.validate();
            return !destinatario.isGroup() && direccion.equals(destinatario.getAddress()) ? destinatario : null;
        } catch (AddressException e) {
            return null;
        }
    }

    private void enviar(InternetAddress destinatario, PlantillasCorreoCita.Mensaje contenido) {
        var correo = mailSender.createMimeMessage();
        try {
            var mensaje = new MimeMessageHelper(correo, true, StandardCharsets.UTF_8.name());
            mensaje.setFrom(remitente);
            mensaje.setTo(destinatario);
            mensaje.setSubject(contenido.asunto());
            mensaje.setText(contenido.texto(), contenido.html());
        } catch (MessagingException e) {
            throw new MailPreparationException("No se pudo preparar la notificación de cita", e);
        }
        mailSender.send(correo);
    }
}
