package mx.unam.aragon.tsp.medisync.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

@Service
public class ArchivoService {

    private final Path directorio;
    private static final long MAX_SIZE = 5 * 1024 * 1024;

    public ArchivoService(
            @Value("${file.upload-dir:uploads}") String ruta) {
        try {
            directorio = Files.createDirectories(
                Path.of(ruta).toAbsolutePath().normalize()
            ).toRealPath();
        } catch (IOException ex) {
            throw new IllegalStateException(
                "No se pudo crear el directorio de archivos", ex);
        }
    }

    public String guardarArchivo(MultipartFile file) {

        if (file.isEmpty()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "El archivo está vacío");
        }

        if (file.getSize() > MAX_SIZE) {
            throw new ResponseStatusException(
                HttpStatus.PAYLOAD_TOO_LARGE,
                "El archivo excede los 5 MB");
        }

        try {
            String extension = detectarExtension(file);
            String original = file.getOriginalFilename();

            if (original == null || original.isBlank()) {
                original = "archivo";
            }

            original = original.replace('\\', '/');
            original = original.substring(original.lastIndexOf('/') + 1);

            // Eliminar caracteres no permitidos.
            original = original.replaceAll(
              "[^\\p{L}\\p{N}._ -]", "_"
            ).strip();

            // Retirar la extensión original.
            int punto = original.lastIndexOf('.');

            if (punto > 0) {
                original = original.substring(0, punto);
            }

            if (original.isBlank()) {
                original = "archivo";
            }

            if (original.length() > 100) {
                original = original.substring (0, 100);
            }

            String nombre = UUID.randomUUID()
                    + "_" + original + extension;
            Path destino = directorio.resolve(nombre);

            try (InputStream entrada = file.getInputStream()) {
                Files.copy(entrada, destino);
            }

            return nombre;

        } catch (IOException ex) {
            throw new ResponseStatusException(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "No se pudo almacenar el archivo", ex);
        }
    }

    private String detectarExtension(MultipartFile file)
            throws IOException {

        try (InputStream entrada = file.getInputStream()) {
            byte[] bytes = entrada.readNBytes(8);

            if (bytes.length >= 5
                    && bytes[0] == '%'
                    && bytes[1] == 'P'
                    && bytes[2] == 'D'
                    && bytes[3] == 'F'
                    && bytes[4] == '-') {
                return ".pdf";
            }

            if (bytes.length >= 3
                    && (bytes[0] & 0xFF) == 0xFF
                    && (bytes[1] & 0xFF) == 0xD8
                    && (bytes[2] & 0xFF) == 0xFF) {
                return ".jpg";
            }

            if (bytes.length >= 8
                    && (bytes[0] & 0xFF) == 0x89
                    && bytes[1] == 'P'
                    && bytes[2] == 'N'
                    && bytes[3] == 'G'
                    && bytes[4] == 13
                    && bytes[5] == 10
                    && bytes[6] == 26
                    && bytes[7] == 10) {
                return ".png";
            }
        }

        throw new ResponseStatusException(
            HttpStatus.UNSUPPORTED_MEDIA_TYPE,
            "Solo se permiten archivos JPG, PNG y PDF");
    }

    public Resource cargarArchivoComoRecursos(String fileName) {
        try {
            Path ruta = directorio.resolve(fileName).normalize();

            if (!ruta.getParent().equals(directorio)
                    || !Files.isRegularFile(ruta)
                    || !Files.isReadable(ruta)
                    || !ruta.toRealPath().startsWith(directorio)) {
                throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Archivo no encontrado");
            }

            return new UrlResource(ruta.toUri());

        } catch (IOException | IllegalArgumentException ex) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Archivo no encontrado");
        }
    }

    public void eliminarArchivo(String fileName) {
    try {
        Path ruta = directorio.resolve(fileName).normalize();

        if (!directorio.equals(ruta.getParent())
                || Files.isSymbolicLink(ruta)) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Nombre de archivo no válido");
        }

        Files.deleteIfExists(ruta);

    } catch (IOException ex) {
        throw new ResponseStatusException(
            HttpStatus.INTERNAL_SERVER_ERROR,
            "No se pudo eliminar el archivo", ex);
    }
    }
}