package mx.unam.aragon.tsp.medisync.repositories;

import mx.unam.aragon.tsp.medisync.models.Cita;
import mx.unam.aragon.tsp.medisync.models.EstadoCita;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface CitaRepository extends MongoRepository<Cita, String> {
    
    // MongoRepository ya incluye métodos como save(), findAll(), findById(), deleteById()

    List<Cita> findByMedicoId(String medicoId);
    
    boolean existsByMedicoIdAndFechaHoraAndEstadoNot(
            String medicoId, LocalDateTime fechaHora, EstadoCita estado);
}