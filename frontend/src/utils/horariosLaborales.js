export const diasLaborales = [
  ['LUNES', 'Lunes'],
  ['MARTES', 'Martes'],
  ['MIERCOLES', 'Miércoles'],
  ['JUEVES', 'Jueves'],
  ['VIERNES', 'Viernes'],
  ['SABADO', 'Sábado'],
  ['DOMINGO', 'Domingo'],
]

export function validarIntervalos(intervalos) {
  if (intervalos.some(({ horaInicio, horaFin }) => !horaInicio || !horaFin || horaInicio >= horaFin)) {
    return 'Indica una hora de entrada anterior a la hora de salida.'
  }

  const ordenados = [...intervalos].sort((a, b) => a.horaInicio.localeCompare(b.horaInicio))
  if (ordenados.some((intervalo, indice) => indice > 0 && ordenados[indice - 1].horaFin > intervalo.horaInicio)) {
    return 'Los intervalos de este día se superponen.'
  }

  return ''
}
