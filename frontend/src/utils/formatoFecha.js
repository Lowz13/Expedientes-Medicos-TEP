export function formatearFechaHora(fechaHora) {
  if (!fechaHora) return 'Sin fecha'

  const [fecha, hora] = fechaHora.split('T')

  if (!fecha || !hora) return 'Fecha no disponible'

  const [anio, mes, dia] = fecha.split('-').map(Number)
  const [horas, minutos] = hora.split(':').map(Number)

  if (
    !anio || !mes || !dia ||
    !Number.isInteger(horas) ||
    !Number.isInteger(minutos)
  ) {
    return 'Fecha no disponible'
  }

  const fechaLocal = new Date(anio, mes - 1, dia, horas, minutos)

  if (
    Number.isNaN(fechaLocal.getTime()) ||
    fechaLocal.getFullYear() !== anio ||
    fechaLocal.getMonth() !== mes - 1 ||
    fechaLocal.getDate() !== dia ||
    fechaLocal.getHours() !== horas ||
    fechaLocal.getMinutes() !== minutos
  ) {
    return 'Fecha no disponible'
  }

  return new Intl.DateTimeFormat('es-MX', {
    day: 'numeric',
    month: 'long',
    year: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
    hour12: true,
  }).format(fechaLocal)
}

export function fechaLocal() {
  const hoy = new Date()
  const anio = hoy.getFullYear()
  const mes = String(hoy.getMonth() + 1).padStart(2, '0')
  const dia = String(hoy.getDate()).padStart(2, '0')
  return `${anio}-${mes}-${dia}`
}

export function formatearIntervaloCita(fechaHora, duracionMinutos = 30) {
  const [fecha, hora] = typeof fechaHora === 'string' ? fechaHora.split('T') : []
  if (!fecha || !hora) return 'Fecha no disponible'

  const [horas, minutos] = hora.split(':').map(Number)
  const fechaUTC = new Date(`${fecha}T00:00:00Z`)
  if (Number.isNaN(fechaUTC.getTime()) || fechaUTC.toISOString().slice(0, 10) !== fecha
      || !Number.isInteger(horas) || horas < 0 || horas > 23
      || !Number.isInteger(minutos) || minutos < 0 || minutos > 59) {
    return 'Fecha no disponible'
  }

  const duracion = duracionMinutos ?? 30
  const fin = horas * 60 + minutos + duracion
  const horaFin = String(Math.floor(fin / 60) % 24).padStart(2, '0')
  const minutoFin = String(fin % 60).padStart(2, '0')
  const diaSiguiente = fin >= 1440 ? ' (+1 día)' : ''
  const fechaVisible = new Intl.DateTimeFormat('es-MX', {
    day: 'numeric', month: 'long', year: 'numeric', timeZone: 'UTC',
  }).format(fechaUTC)
  return `${fechaVisible} · ${hora.slice(0, 5)}–${horaFin}:${minutoFin}${diaSiguiente} · ${duracion} min`
}
