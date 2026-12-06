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