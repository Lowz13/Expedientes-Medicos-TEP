export const estadoVisibleCita = {
  PROGRAMADA: 'programada',
  EN_HORARIO: 'en-horario',
  PENDIENTE: 'pendiente',
  ATENDIDA: 'atendida',
  CANCELADA: 'cancelada',
}

export function intervaloCita(cita) {
  if (typeof cita.fechaHora !== 'string') return null
  const partes = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})(?::(\d{2})(?:\.(\d{1,9}))?)?$/.exec(cita.fechaHora)
  if (!partes) return null

  const [, anio, mes, dia, hora, minuto, segundo = '0', fraccion = ''] = partes
  const fecha = new Date(0)
  fecha.setFullYear(Number(anio), Number(mes) - 1, Number(dia))
  fecha.setHours(Number(hora), Number(minuto), Number(segundo), Number(fraccion.padEnd(3, '0').slice(0, 3)))
  if (fecha.getFullYear() !== Number(anio) || fecha.getMonth() !== Number(mes) - 1
      || fecha.getDate() !== Number(dia) || fecha.getHours() !== Number(hora)
      || fecha.getMinutes() !== Number(minuto) || fecha.getSeconds() !== Number(segundo)) return null

  const inicio = fecha.getTime()
  const duracion = [15, 30, 45, 60].includes(cita.duracionMinutos) ? cita.duracionMinutos : 30
  // La hora del fin se calcula en tiempo local, igual que LocalDateTime en el backend.
  fecha.setMinutes(fecha.getMinutes() + duracion)
  return { inicio, fin: fecha.getTime() }
}

function clasificar(cita, intervalo, ahora) {
  if (cita.estado === 'ATENDIDA') return estadoVisibleCita.ATENDIDA
  if (cita.estado === 'CANCELADA') return estadoVisibleCita.CANCELADA
  if (!intervalo || ahora < intervalo.inicio) return estadoVisibleCita.PROGRAMADA
  return ahora < intervalo.fin ? estadoVisibleCita.EN_HORARIO : estadoVisibleCita.PENDIENTE
}

export function obtenerEstadoVisible(cita, ahora) {
  return clasificar(cita, intervaloCita(cita), ahora)
}

export function puedeAtenderCita(cita, ahora) {
  const estado = obtenerEstadoVisible(cita, ahora)
  return cita.estado === 'PROGRAMADA' && (estado === estadoVisibleCita.EN_HORARIO || estado === estadoVisibleCita.PENDIENTE)
}

const orden = {
  [estadoVisibleCita.EN_HORARIO]: 0,
  [estadoVisibleCita.PROGRAMADA]: 1,
  [estadoVisibleCita.PENDIENTE]: 2,
  [estadoVisibleCita.ATENDIDA]: 3,
  [estadoVisibleCita.CANCELADA]: 3,
}

export function ordenarCitas(citas, ahora) {
  return citas.map((cita) => {
    const intervalo = intervaloCita(cita)
    return { cita, inicio: intervalo?.inicio ?? null, grupo: orden[clasificar(cita, intervalo, ahora)] }
  }).sort((a, b) => {
    if (a.inicio === null) return b.inicio === null ? a.grupo - b.grupo : 1
    if (b.inicio === null) return -1
    if (a.grupo !== b.grupo) return a.grupo - b.grupo
    return a.grupo <= 1 ? a.inicio - b.inicio : b.inicio - a.inicio
  }).map(({ cita }) => cita)
}
