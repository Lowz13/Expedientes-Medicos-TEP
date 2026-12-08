package mx.unam.aragon.tsp.medisync.repositories;

import mx.unam.aragon.tsp.medisync.models.Cita;
import mx.unam.aragon.tsp.medisync.models.EstadoCita;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface CitaRepository extends MongoRepository<Cita, String> {
    
    // MongoRepository ya incluye métodos como save(), findAll(), findById(), deleteById()

    List<Cita> findByMedicoId(String medicoId);
    
    @Query("{ '$or': [{ 'medicoId': ?0 }, { 'pacienteId': ?1 }], "
            + "'fechaHora': { '$gte': ?2, '$lt': ?3 }, 'estado': { '$ne': 'CANCELADA' } }")
    List<Cita> buscarPosiblesTraslapes(String medicoId, String pacienteId,
                                      LocalDateTime desde, LocalDateTime hasta);

    List<Cita> findByMedicoIdAndEstadoAndFechaHoraAfter(
            String medicoId, EstadoCita estado, LocalDateTime fechaHora);
}
