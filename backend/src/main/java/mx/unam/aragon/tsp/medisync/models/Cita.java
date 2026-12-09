package mx.unam.aragon.tsp.medisync.models;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import java.time.LocalDateTime;

@Document(collection = "citas")
@CompoundIndexes({
    @CompoundIndex(name = "citas_medico_fecha", def = "{'medicoId': 1, 'fechaHora': 1}"),
    @CompoundIndex(name = "citas_paciente_fecha", def = "{'pacienteId': 1, 'fechaHora': 1}")
})
public class Cita {

    public static final int DURACION_PREDETERMINADA = 30;
    public static final int DURACION_MAXIMA = 60;

    @Id
    private String id;
    
    private String pacienteId; 
    private String medicoId;   
    private LocalDateTime fechaHora;
    private Integer duracionMinutos;
    private String motivo; // Motivo de la cita, opcional
    
    // Variable agregada aquí arriba, con las demás
    private EstadoCita estado = EstadoCita.PROGRAMADA; // Estado de la cita: PROGRAMADA, CANCELADA, ATENDIDA

    @Transient
    private boolean cierrePendiente;

    public boolean isCierrePendiente() { return cierrePendiente; }
    public void setCierrePendiente(boolean cierrePendiente) { this.cierrePendiente = cierrePendiente; }

    // Constructores
    public Cita() {}

    public Cita(String pacienteId, String medicoId, LocalDateTime fechaHora, String motivo, EstadoCita estado) {
        this.pacienteId = pacienteId;
        this.medicoId = medicoId;
        this.fechaHora = fechaHora;
        this.motivo = motivo;
        this.estado = EstadoCita.PROGRAMADA;
    }

    // Getters y Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getPacienteId() { return pacienteId; }
    public void setPacienteId(String pacienteId) { this.pacienteId = pacienteId; }

    public String getMedicoId() { return medicoId; }
    public void setMedicoId(String medicoId) { this.medicoId = medicoId; }

    public LocalDateTime getFechaHora() { return fechaHora; }
    public void setFechaHora(LocalDateTime fechaHora) { this.fechaHora = fechaHora; }

    public static boolean duracionValida(int minutos) {
        return minutos >= 15 && minutos <= DURACION_MAXIMA && minutos % 15 == 0;
    }

    public int getDuracionMinutos() {
        return duracionMinutos == null ? DURACION_PREDETERMINADA : duracionMinutos;
    }

    public void setDuracionMinutos(Integer duracionMinutos) { this.duracionMinutos = duracionMinutos; }

    public LocalDateTime calcularFin() { return fechaHora.plusMinutes(getDuracionMinutos()); }

    public String getMotivo() { return motivo;}
    public void setMotivo(String motivo) { this.motivo = motivo; }
    
    public EstadoCita getEstado() { return estado; }
    public void setEstado(EstadoCita estado) { this.estado = estado; }
    
}