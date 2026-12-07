package mx.unam.aragon.tsp.medisync.controllers;

import mx.unam.aragon.tsp.medisync.models.Consulta;
import mx.unam.aragon.tsp.medisync.repositories.ConsultaRepository;
import mx.unam.aragon.tsp.medisync.services.ArchivoService;

import org.springframework.core.io.Resource;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import mx.unam.aragon.tsp.medisync.models.Medico;
import mx.unam.aragon.tsp.medisync.repositories.MedicoRepository;
import org.springframework.security.core.Authentication;

import java.util.Map;

@RestController
@RequestMapping("/api/archivos")
public class ArchivoController {

    private final ArchivoService archivoService;
    private final ConsultaRepository consultaRepository;
    private final MongoTemplate mongoTemplate;
    private final MedicoRepository medicoRepository;

    public ArchivoController(
            ArchivoService archivoService,
            ConsultaRepository consultaRepository,
            MongoTemplate mongoTemplate,
            MedicoRepository medicoRepository) {

        this.archivoService = archivoService;
        this.consultaRepository = consultaRepository;
        this.mongoTemplate = mongoTemplate;
        this.medicoRepository = medicoRepository;
    }

    // Solo MEDICO puede subir archivos clínicos.
    @PostMapping("/subir")
    @PreAuthorize("hasRole('MEDICO')")
    public ResponseEntity<Map<String, String>> subirArchivo(
            @RequestParam("file") MultipartFile file,
            @RequestParam("consultaId") String consultaId,
            @RequestParam("pacienteId") String pacienteId) {

        Consulta consulta = consultaRepository.findById(consultaId)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Consulta no encontrada"));

        if (!pacienteId.equals(consulta.getPacienteId())) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "La consulta no pertenece al paciente seleccionado");
        }

        String nombre = archivoService.guardarArchivo(file);

        Query query = new Query(
            Criteria.where("_id").is(consultaId)
                .and("pacienteId").is(pacienteId)
        );

        mongoTemplate.updateFirst(
            query,
            new Update().addToSet("archivos", nombre),
            Consulta.class
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(
            Map.of(
                "fileName", nombre,
                "consultaId", consultaId,
                "mensaje", "Archivo guardado correctamente"
            )
        );
    }

    // ADMIN y MEDICO pueden descargar archivos clínicos.
    @GetMapping("/descargar/{fileName:.+}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEDICO')")
    public ResponseEntity<Resource> descargarArchivo(
            @PathVariable String fileName) {

        Query query = new Query(
            Criteria.where("archivos").is(fileName)
        );

        if (!mongoTemplate.exists(query, Consulta.class)) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Archivo clínico no encontrado");
        }

        Resource resource =
            archivoService.cargarArchivoComoRecursos(fileName);

        MediaType tipo = MediaType.APPLICATION_OCTET_STREAM;

        if (fileName.endsWith(".pdf")) {
            tipo = MediaType.APPLICATION_PDF;
        } else if (fileName.endsWith(".png")) {
            tipo = MediaType.IMAGE_PNG;
        } else if (fileName.endsWith(".jpg")) {
            tipo = MediaType.IMAGE_JPEG;
        }

        return ResponseEntity.ok()
            .contentType(tipo)
            .header("X-Content-Type-Options", "nosniff")
            .header(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"" + resource.getFilename() + "\"")
            .body(resource);
    }

    @DeleteMapping("/{consultaId}/{fileName:.+}")
    @PreAuthorize("hasRole('MEDICO')")
    public ResponseEntity<Void> eliminarArchivo(
        @PathVariable String consultaId,
        @PathVariable String fileName,
        Authentication authentication) {

    Medico medico = medicoRepository
        .findByUsuarioId(authentication.getName())
        .filter(Medico::isActivo)
        .orElseThrow(() -> new ResponseStatusException(
            HttpStatus.FORBIDDEN,
            "No existe un perfil médico activo"));

    Consulta consulta = consultaRepository
        .findById(consultaId)
        .orElseThrow(() -> new ResponseStatusException(
            HttpStatus.NOT_FOUND,
            "Consulta no encontrada"));

    if (!medico.getId().equals(consulta.getMedicoId())) {
        throw new ResponseStatusException(
            HttpStatus.FORBIDDEN,
            "Solo puedes eliminar archivos de tus propias consultas");
    }

    if (!consulta.getArchivos().contains(fileName)) {
        throw new ResponseStatusException(
            HttpStatus.NOT_FOUND,
            "El archivo no pertenece a esta consulta");
    }

    Query query = new Query(
        Criteria.where("_id").is(consultaId)
            .and("medicoId").is(medico.getId())
            .and("archivos").is(fileName)
    );

    var resultado = mongoTemplate.updateFirst(
        query,
        new Update().pull("archivos", fileName),
        Consulta.class
    );

    if (resultado.getModifiedCount() == 0) {
        throw new ResponseStatusException(
            HttpStatus.NOT_FOUND,
            "No se encontró la asociación del archivo");
    }

    try {
        archivoService.eliminarArchivo(fileName);
    } catch (RuntimeException ex) {
        // Recuperar la asociación si falla la eliminación física.
        mongoTemplate.updateFirst(
            new Query(Criteria.where("_id").is(consultaId)),
            new Update().addToSet("archivos", fileName),
            Consulta.class
        );

        throw ex;
    }

    return ResponseEntity.noContent().build();
    }
}