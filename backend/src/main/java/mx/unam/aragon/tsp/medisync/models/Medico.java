package mx.unam.aragon.tsp.medisync.models;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import java.util.List;

@Document(collection = "medicos")
public class Medico {

    @Id
    private String id;

    @Indexed(unique = true) // Relación 1:0..1 con usuario (único)
    private String usuarioId;

    private String nombre;
    private String apellidoPaterno;
    private String apellidoMaterno;
    private String telefono;
    private String especialidad;
    private String cedulaProfesional;
    private List<String> horarios; // Franjas u horarios disponibles
    private List<HorarioLaboral> horariosLaborales;
    private boolean activo = true;

    public Medico() {
        // Constructor vacío necesario para que Spring Boot pueda instanciar la clase
    }
    

    public Medico(String usuarioId, String nombre, String apellidoPaterno, String apellidoMaterno, String telefono,
            String especialidad, String cedulaProfesional, boolean activo) {
        this.usuarioId = usuarioId;
        this.nombre = nombre;
        this.apellidoPaterno = apellidoPaterno;
        this.apellidoMaterno = apellidoMaterno;
        this.telefono = telefono;
        this.especialidad = especialidad;
        this.cedulaProfesional = cedulaProfesional;
        this.activo = activo;
    }
    // Getters y Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUsuarioId() { return usuarioId; }
    public void setUsuarioId(String usuarioId) { this.usuarioId = usuarioId; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getApellidoPaterno() {return apellidoPaterno;}
    public void setApellidoPaterno(String apellidoPaterno) {this.apellidoPaterno = apellidoPaterno;}

    public String getApellidoMaterno() {return apellidoMaterno;}
    public void setApellidoMaterno(String apellidoMaterno) {this.apellidoMaterno = apellidoMaterno;}

    public String getTelefono() {return telefono;}
    public void setTelefono(String telefono) {this.telefono = telefono;}

    public String getEspecialidad() { return especialidad; }
    public void setEspecialidad(String especialidad) { this.especialidad = especialidad; }

    public String getCedulaProfesional() { return cedulaProfesional; }
    public void setCedulaProfesional(String cedulaProfesional) { this.cedulaProfesional = cedulaProfesional; }

    // El campo estructurado ausente identifica documentos anteriores al selector semanal.
    public List<HorarioLaboral> horariosEfectivos() {
        if (horariosLaborales != null) return horariosLaborales;
        try {
            return HorarioLaboral.convertir(horarios);
        } catch (IllegalArgumentException e) {
            return List.of();
        }
    }

    public List<HorarioLaboral> getHorariosLaborales() { return horariosLaborales; }
    public void setHorariosLaborales(List<HorarioLaboral> horariosLaborales) {
        this.horariosLaborales = horariosLaborales;
    }

    public List<String> getHorarios() { return horarios; }
    public void setHorarios(List<String> horarios) { this.horarios = horarios; }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
  

}