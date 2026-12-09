package mx.unam.aragon.tsp.medisync.services;

import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import mx.unam.aragon.tsp.medisync.models.Cita;
import mx.unam.aragon.tsp.medisync.models.Medico;
import mx.unam.aragon.tsp.medisync.models.Paciente;
import org.springframework.web.util.HtmlUtils;

final class PlantillasCorreoCita {

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern(
            "EEEE, d 'de' MMMM 'de' uuuu", Locale.forLanguageTag("es-MX"));
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    record Mensaje(String asunto, String texto, String html) {}
    private record Dato(String etiqueta, String valor) {}

    private PlantillasCorreoCita() {}

    static Mensaje confirmacion(Paciente paciente, Medico medico, Cita cita) {
        List<Dato> datos = datosComunes(paciente, medico, cita);
        if (medico.getEspecialidad() != null && !medico.getEspecialidad().isBlank()) {
            datos.add(new Dato("Especialidad", medico.getEspecialidad()));
        }
        datos.add(new Dato("Motivo de la cita", cita.getMotivo() == null || cita.getMotivo().isBlank()
                ? "Sin motivo registrado" : cita.getMotivo()));
        return construir("Confirmación de tu cita médica", "Programada", "#147267",
                paciente, datos, "Tu cita médica ha sido registrada correctamente.",
                "Te recomendamos llegar 10 minutos antes. Si necesitas modificar tu cita, comunícate con recepción.");
    }

    static Mensaje cancelacion(Paciente paciente, Medico medico, Cita cita) {
        List<Dato> datos = datosComunes(paciente, medico, cita);
        datos.add(new Dato("Motivo de cancelación", "La cita ya no podrá realizarse en el horario programado."));
        return construir("Cancelación de tu cita médica", "Cancelada", "#a33c3c",
                paciente, datos, "Tu cita médica fue cancelada. Lamentamos las molestias.",
                "Si deseas programar otra cita, comunícate con recepción.");
    }

    private static List<Dato> datosComunes(Paciente paciente, Medico medico, Cita cita) {
        // fechaHora ya representa la hora local de la clínica (America/Mexico_City).
        var inicio = cita.getFechaHora();
        var fin = cita.calcularFin();
        String fecha = inicio.format(FECHA);
        String horario = inicio.format(HORA) + "–" + fin.format(HORA) + " horas";
        if (!inicio.toLocalDate().equals(fin.toLocalDate())) horario += " (fin al día siguiente)";

        List<Dato> datos = new ArrayList<>();
        datos.add(new Dato("Paciente", nombreCompleto(paciente.getNombre(),
                paciente.getApellidoPaterno(), paciente.getApellidoMaterno())));
        datos.add(new Dato("ID del paciente", cita.getPacienteId()));
        datos.add(new Dato("ID de la cita", cita.getId()));
        datos.add(new Dato("Médico", nombreCompleto(medico.getNombre(),
                medico.getApellidoPaterno(), medico.getApellidoMaterno())));
        datos.add(new Dato("Fecha", Character.toUpperCase(fecha.charAt(0)) + fecha.substring(1)));
        datos.add(new Dato("Horario", horario));
        datos.add(new Dato("Duración", cita.getDuracionMinutos() + " minutos"));
        return datos;
    }

    private static Mensaje construir(String titulo, String estado, String color, Paciente paciente, List<Dato> datos,
                                     String mensaje, String instrucciones) {
        String saludo = "Hola, " + nombreCompleto(paciente.getNombre(),
                paciente.getApellidoPaterno(), paciente.getApellidoMaterno()) + ".";
        StringBuilder texto = new StringBuilder("MediSync\n")
                .append(titulo).append("\nEstado: ").append(estado)
                .append("\n\n").append(saludo).append("\n").append(mensaje).append("\n\n");
        StringBuilder filas = new StringBuilder();
        for (Dato dato : datos) {
            texto.append(dato.etiqueta()).append(": ").append(dato.valor()).append("\n");
            filas.append("""
                    <tr><th scope="row" valign="top" style="text-align:left;padding:8px;border-bottom:1px solid #e2e8f0;">%s</th>
                    <td valign="top" style="padding:8px;border-bottom:1px solid #e2e8f0;overflow-wrap:anywhere;">%s</td></tr>
                    """.formatted(escapar(dato.etiqueta()), escapar(dato.valor()).replace("\n", "<br>")));
        }
        texto.append("\n").append(instrucciones)
                .append("\n\nAtentamente,\nEquipo de MediSync\n\nEste es un correo automático.");
        String html = """
                <!doctype html>
                <html lang="es-MX">
                <head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1"></head>
                <body style="margin:0;background:#f5f8fb;color:#203047;font:16px/1.5 Arial,sans-serif;">
                  <table role="presentation" width="100%%" cellspacing="0" cellpadding="0">
                    <tr><td align="center" style="padding:16px 8px;">
                      <table role="presentation" width="100%%" cellspacing="0" cellpadding="0"
                             style="max-width:600px;background:#ffffff;border:1px solid #e2e8f0;">
                        <tr><td style="padding:16px 20px;background:#176b87;color:#ffffff;font-size:24px;font-weight:bold;">
                          MediSync
                        </td></tr>
                        <tr><td style="padding:16px 20px;background:%s;color:#ffffff;">
                          <h1 style="margin:0;font-size:22px;">%s</h1>
                          <p style="margin:4px 0 0;">Estado: <strong>%s</strong></p>
                        </td></tr>
                        <tr><td style="padding:20px;">
                          <p style="margin:0 0 12px;">%s</p>
                          <p style="margin:0 0 16px;">%s</p>
                          <table width="100%%" cellspacing="0" cellpadding="0"
                                 style="background:#f5f8fb;border:1px solid #e2e8f0;font-size:15px;">
                            %s
                          </table>
                          <p>%s</p>
                          <p>Atentamente,<br>Equipo de MediSync</p>
                        </td></tr>
                        <tr><td style="padding:12px 20px;background:#f5f8fb;color:#64748b;font-size:13px;">
                          Este es un correo automático.
                        </td></tr>
                      </table>
                    </td></tr>
                  </table>
                </body>
                </html>
                """.formatted(color, escapar(titulo), escapar(estado), escapar(saludo), escapar(mensaje),
                filas.toString(), escapar(instrucciones));
        return new Mensaje("MediSync | " + titulo, texto.toString(), html);
    }

    private static String nombreCompleto(String... partes) {
        StringBuilder nombre = new StringBuilder();
        for (String parte : partes) {
            if (parte == null || parte.isBlank()) continue;
            if (!nombre.isEmpty()) nombre.append(' ');
            nombre.append(parte.trim());
        }
        return nombre.toString();
    }

    private static String escapar(String valor) {
        return valor == null ? "" : HtmlUtils.htmlEscape(valor, StandardCharsets.UTF_8.name());
    }
}
