package mx.unam.aragon.tsp.medisync.dtos;

import com.fasterxml.jackson.annotation.JsonSetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import mx.unam.aragon.tsp.medisync.models.Rol;

public class UsuarioRequestDto extends UsuarioDatosDto {

    @NotBlank(message = "La contraseña es obligatoria")
    @Size(min = 8, message = "La contraseña debe tener al menos 8 caracteres")
    private String password;

    @NotNull(message = "El rol es obligatorio")
    private Rol rol;

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public Rol getRol() { return rol; }

    @JsonSetter("rol")
    public void setRol(Object valor) {
        if (valor instanceof String nombre) {
            rol = Rol.valueOf(nombre);
        } else if (valor instanceof Rol rolInterno) {
            rol = rolInterno;
        } else {
            throw new IllegalArgumentException("Indica el nombre del rol");
        }
    }
}
