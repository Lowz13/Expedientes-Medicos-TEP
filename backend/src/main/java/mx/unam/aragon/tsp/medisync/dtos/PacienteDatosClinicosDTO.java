package mx.unam.aragon.tsp.medisync.dtos;

import mx.unam.aragon.tsp.medisync.models.Paciente;

public record PacienteDatosClinicosDTO(String alergias, String antecedentes) {
    public PacienteDatosClinicosDTO(Paciente paciente) {
        this(paciente.getAlergias(), paciente.getAntecedentes());
    }
}
