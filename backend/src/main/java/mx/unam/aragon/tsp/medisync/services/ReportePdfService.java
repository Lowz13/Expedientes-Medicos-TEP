package mx.unam.aragon.tsp.medisync.services;

import com.lowagie.text.*;
import com.lowagie.text.pdf.*;

import mx.unam.aragon.tsp.medisync.models.Consulta;
import mx.unam.aragon.tsp.medisync.models.Paciente;
import mx.unam.aragon.tsp.medisync.models.Medico;
import mx.unam.aragon.tsp.medisync.repositories.PacienteRepository;
import mx.unam.aragon.tsp.medisync.repositories.MedicoRepository;

import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class ReportePdfService {

    // Colores institucionales de MediSync
    private static final Color PRIMARIO = Color.decode("#176b87");
    private static final Color SECUNDARIO = Color.decode("#149c91");
    private static final Color FONDO = Color.decode("#f5f8fb");
    private static final Color TEXTO = Color.decode("#203047");
    private static final Color MUTED = Color.decode("#64748b");
    private static final Color BORDES = Color.decode("#e2e8f0");
    private static final Color FONDO_SECCION = Color.decode("#eaf5f7");

    private final PacienteRepository pacienteRepository;
    private final MedicoRepository medicoRepository;

    public ReportePdfService(
            PacienteRepository pacienteRepository,
            MedicoRepository medicoRepository) {

        this.pacienteRepository = pacienteRepository;
        this.medicoRepository = medicoRepository;
    }

    public ByteArrayInputStream generarReportePdf(Consulta consulta) {

        ByteArrayOutputStream out = new ByteArrayOutputStream();

        Document document = new Document(
                PageSize.A4, 40, 40, 40, 65
        );

        try {

            Paciente paciente = consulta.getPacienteId() != null
                    ? pacienteRepository.findById(consulta.getPacienteId())
                        .orElse(null)
                    : null;

            Medico medico = consulta.getMedicoId() != null
                    ? medicoRepository.findById(consulta.getMedicoId())
                        .orElse(null)
                    : null;

            String nombrePaciente = paciente != null
                    ? nombreCompleto(
                        paciente.getNombre(),
                        paciente.getApellidoPaterno(),
                        paciente.getApellidoMaterno())
                    : "Paciente no disponible";

            String nombreMedico = medico != null
                    ? nombreCompleto(
                        medico.getNombre(),
                        medico.getApellidoPaterno(),
                        medico.getApellidoMaterno())
                    : "Médico no disponible";

            String fecha = consulta.getFechaConsulta() != null
                    ? consulta.getFechaConsulta().format(
                        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
                    : "No especificada";

            PdfWriter writer = PdfWriter.getInstance(document, out);

            // Pie de página en todas las páginas
            writer.setPageEvent(new PdfPageEventHelper() {
                @Override
                public void onEndPage(PdfWriter writer, Document doc) {

                    PdfContentByte canvas = writer.getDirectContent();

                    canvas.setColorStroke(SECUNDARIO);
                    canvas.setLineWidth(1.2f);
                    canvas.moveTo(doc.left(), 46);
                    canvas.lineTo(doc.right(), 46);
                    canvas.stroke();

                    ColumnText.showTextAligned(
                            canvas,
                            Element.ALIGN_LEFT,
                            new Phrase(
                                "MediSync | Documento clínico confidencial",
                                fuente(8, Font.BOLD, PRIMARIO)),
                            doc.left(), 32, 0
                    );

                    ColumnText.showTextAligned(
                            canvas,
                            Element.ALIGN_LEFT,
                            new Phrase(
                                "Generado electrónicamente por el sistema",
                                fuente(8, Font.NORMAL, MUTED)),
                            doc.left(), 20, 0
                    );

                    ColumnText.showTextAligned(
                            canvas,
                            Element.ALIGN_RIGHT,
                            new Phrase(
                                "Página " + writer.getPageNumber(),
                                fuente(8, Font.NORMAL, MUTED)),
                            doc.right(), 32, 0
                    );
                }
            });

            document.addTitle("MediSync - Reporte de consulta médica");
            document.addAuthor("MediSync");

            document.open();

            // Encabezado institucional
            PdfPTable encabezado = new PdfPTable(1);
            encabezado.setWidthPercentage(100);

            PdfPCell cabecera = new PdfPCell();
            cabecera.setBackgroundColor(PRIMARIO);
            cabecera.setBorder(Rectangle.NO_BORDER);
            cabecera.setPadding(20);

            cabecera.addElement(new Paragraph(
                    "MediSync",
                    fuente(28, Font.BOLD, Color.WHITE)
            ));

            cabecera.addElement(new Paragraph(
                    "Sistema de gestión de expedientes médicos",
                    fuente(10, Font.NORMAL, Color.WHITE)
            ));

            Paragraph titulo = new Paragraph(
                    "Reporte de consulta médica",
                    fuente(17, Font.BOLD, Color.WHITE)
            );

            titulo.setSpacingBefore(14);
            cabecera.addElement(titulo);

            encabezado.addCell(cabecera);
            document.add(encabezado);

            // Información de la consulta
            Paragraph referencia = new Paragraph(
                    "Consulta: " + textoSeguro(consulta.getId())
                            + "\nFecha y hora: " + fecha,
                    fuente(9, Font.NORMAL, MUTED)
            );

            referencia.setSpacingBefore(15);
            referencia.setSpacingAfter(15);
            document.add(referencia);

            // Información del paciente y médico
            PdfPTable datos = new PdfPTable(2);
            datos.setWidthPercentage(100);
            datos.setSpacingAfter(22);

            datos.addCell(crearTarjeta(
                    "PACIENTE",
                    nombrePaciente,
                    consulta.getPacienteId()
            ));

            datos.addCell(crearTarjeta(
                    "MÉDICO TRATANTE",
                    nombreMedico,
                    consulta.getMedicoId()
            ));

            document.add(datos);

            // Información clínica
            agregarSeccion(
                    document,
                    "01  |  Diagnóstico",
                    consulta.getDiagnostico()
            );

            agregarSeccion(
                    document,
                    "02  |  Tratamiento / Receta",
                    consulta.getTratamiento()
            );

            agregarSeccion(
                    document,
                    "03  |  Notas médicas",
                    consulta.getNotasMedicas()
            );

        } catch (Exception e) {

            throw new RuntimeException(
                    "Error al generar el reporte PDF", e
            );

        } finally {

            if (document.isOpen()) {
                document.close();
            }
        }

        return new ByteArrayInputStream(out.toByteArray());
    }

    private static Font fuente(int size, int estilo, Color color) {

        return FontFactory.getFont(
                FontFactory.HELVETICA,
                size,
                estilo,
                color
        );
    }

    private static PdfPCell crearTarjeta(
            String etiqueta,
            String nombre,
            String id) {

        PdfPCell celda = new PdfPCell();

        celda.setBackgroundColor(FONDO);
        celda.setBorderColor(BORDES);
        celda.setPadding(13);

        celda.addElement(new Paragraph(
                etiqueta,
                fuente(10, Font.BOLD, PRIMARIO)
        ));

        Paragraph nombreParrafo = new Paragraph(
                nombre,
                fuente(13, Font.BOLD, TEXTO)
        );

        nombreParrafo.setSpacingBefore(6);
        celda.addElement(nombreParrafo);

        Paragraph idParrafo = new Paragraph(
                "ID: " + textoSeguro(id),
                fuente(8, Font.NORMAL, MUTED)
        );

        idParrafo.setSpacingBefore(5);
        celda.addElement(idParrafo);

        return celda;
    }

    private static void agregarSeccion(
            Document document,
            String titulo,
            String contenido) throws DocumentException {

        PdfPTable tabla = new PdfPTable(1);
        tabla.setWidthPercentage(100);
        tabla.setSpacingAfter(18);
        tabla.setSplitRows(true);
        tabla.setSplitLate(false);

        PdfPCell encabezado = new PdfPCell(
                new Phrase(titulo, fuente(12, Font.BOLD, PRIMARIO))
        );

        encabezado.setBackgroundColor(FONDO_SECCION);
        encabezado.setBorder(Rectangle.NO_BORDER);
        encabezado.setPadding(11);

        tabla.addCell(encabezado);
        tabla.setHeaderRows(1);

        PdfPCell cuerpo = new PdfPCell();

        cuerpo.setBorderColor(BORDES);
        cuerpo.setPadding(13);

        Paragraph parrafo = new Paragraph(
                textoSeguro(contenido),
                fuente(11, Font.NORMAL, TEXTO)
        );

        parrafo.setLeading(17);

        cuerpo.addElement(parrafo);
        tabla.addCell(cuerpo);

        document.add(tabla);
    }

    private static String nombreCompleto(String... partes) {

        String nombre = Stream.of(partes)
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(parte -> !parte.isBlank())
                .collect(Collectors.joining(" "));

        return nombre.isBlank() ? "No disponible" : nombre;
    }

    private static String textoSeguro(String texto) {

        return texto == null || texto.isBlank()
                ? "No especificado"
                : texto;
    }
}