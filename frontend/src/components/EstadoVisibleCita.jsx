import { CalendarCheck, CalendarClock, CalendarX, Clock3, TriangleAlert } from 'lucide-react'
import { estadoVisibleCita, obtenerEstadoVisible } from '../utils/estadoCita'
import './EstadoVisibleCita.css'

const etiquetas = {
  [estadoVisibleCita.PROGRAMADA]: ['Programada', CalendarClock],
  [estadoVisibleCita.EN_HORARIO]: ['En horario de atención', Clock3],
  [estadoVisibleCita.PENDIENTE]: ['Pendiente de atención', TriangleAlert],
  [estadoVisibleCita.ATENDIDA]: ['Atendida', CalendarCheck],
  [estadoVisibleCita.CANCELADA]: ['Cancelada', CalendarX],
}

export default function EstadoVisibleCita({ cita, ahora }) {
  const estado = obtenerEstadoVisible(cita, ahora)
  const [etiqueta, Icono] = etiquetas[estado]
  return (
    <span className={`estado-cita estado-cita--${estado}`}>
      <Icono size={16} aria-hidden="true" />
      {etiqueta}
    </span>
  )
}
