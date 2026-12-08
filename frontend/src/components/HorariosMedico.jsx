import { CalendarClock, Plus, X } from 'lucide-react'
import Button from './Button'
import { diasLaborales, validarIntervalos } from '../utils/horariosLaborales'
import '../styles/horariosCitas.css'

function HorariosMedico({ horarios, horariosAnteriores, onCambiarDia, disabled }) {
  return (
    <fieldset className="medisync-horarios" disabled={disabled}>
      <legend><CalendarClock size={16} aria-hidden="true" /> Horario laboral semanal</legend>
      {horariosAnteriores.length > 0 && (
        <p>Horarios anteriores pendientes de configuración. {horariosAnteriores.join('; ')}</p>
      )}
      {diasLaborales.map(([dia, nombre]) => {
        const intervalos = horarios.filter((intervalo) => intervalo.dia === dia)
        const error = validarIntervalos(intervalos)

        function agregarIntervalo() {
          onCambiarDia(dia, [...intervalos, { dia, horaInicio: '', horaFin: '' }])
        }

        function cambiarHora(indice, campo, valor) {
          onCambiarDia(dia, intervalos.map((intervalo, posicion) =>
            posicion === indice ? { ...intervalo, [campo]: valor } : intervalo
          ))
        }

        return (
          <fieldset className="medisync-horario-dia" key={dia}>
            <legend>{nombre}</legend>
            <label>
              <input
                type="checkbox"
                checked={intervalos.length > 0}
                onChange={(evento) => evento.target.checked ? agregarIntervalo() : onCambiarDia(dia, [])}
              /> Laborable
            </label>
            {intervalos.map((intervalo, indice) => (
              <div className="medisync-intervalo" key={indice}>
                <label className="medisync-horario-campo">
                  Entrada
                  <input
                    className="medisync-input"
                    type="time"
                    value={intervalo.horaInicio}
                    onChange={(evento) => cambiarHora(indice, 'horaInicio', evento.target.value)}
                    aria-invalid={Boolean(error)}
                    required
                  />
                </label>
                <label className="medisync-horario-campo">
                  Salida
                  <input
                    className="medisync-input"
                    type="time"
                    value={intervalo.horaFin}
                    onChange={(evento) => cambiarHora(indice, 'horaFin', evento.target.value)}
                    aria-invalid={Boolean(error)}
                    required
                  />
                </label>
                <Button
                  variant="secondary"
                  icon={X}
                  onClick={() => onCambiarDia(dia, intervalos.filter((_, posicion) => posicion !== indice))}
                >
                  Retirar intervalo
                </Button>
              </div>
            ))}
            {error && <p className="medisync-horario-error" role="alert">{error}</p>}
            {intervalos.length > 0 && (
              <Button variant="secondary" icon={Plus} onClick={agregarIntervalo}>Agregar intervalo</Button>
            )}
          </fieldset>
        )
      })}
    </fieldset>
  )
}

export default HorariosMedico
