package mx.unam.aragon.tsp.medisync.controllers;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice(assignableTypes = {CitaController.class, ConsultaController.class, MedicoController.class, UsuarioController.class})
public class ErroresAgendaControllerAdvice {

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> responderErrorDeNegocio(ResponseStatusException error) {
        return ResponseEntity.status(error.getStatusCode()).body(error.getBody());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail responderSolicitudInvalida() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Los datos de la solicitud no tienen un formato válido");
    }
}
