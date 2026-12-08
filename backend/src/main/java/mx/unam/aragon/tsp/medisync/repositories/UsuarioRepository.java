package mx.unam.aragon.tsp.medisync.repositories;

import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.data.mongodb.repository.MongoRepository;
import mx.unam.aragon.tsp.medisync.models.Rol;
import mx.unam.aragon.tsp.medisync.models.Usuario;

@Repository
public interface UsuarioRepository extends MongoRepository<Usuario, String> {
    Optional<Usuario> findByUsername(String username);

    Optional<Usuario> findByCorreo(String correo);

    boolean existsByCorreo(String correo);

    boolean existsByUsername(String username);

    Optional<Usuario> findByUsernameOrCorreo(String username, String correo);

    List<Usuario> findByRol(Rol rol);
    
    List<Usuario> findByActivoTrue();

    long countByRolAndActivoTrue(Rol rol);
}