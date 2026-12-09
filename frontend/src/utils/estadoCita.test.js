import { describe, expect, test } from 'vitest'
import {
  estadoVisibleCita as estado, intervaloCita, obtenerEstadoVisible, ordenarCitas, puedeAtenderCita,
} from './estadoCita'

const referencia = new Date(2026, 11, 9, 10, 0).getTime()
const cita = (id, fechaHora, estado = 'PROGRAMADA', duracionMinutos) => ({ id, fechaHora, estado, duracionMinutos })

describe('estado visible y ordenamiento de citas', () => {
  test('incluye el inicio y excluye el fin del horario de atención', () => {
    const programada = cita('cita', '2026-12-09T10:00:00', 'PROGRAMADA', 45)
    const fin = new Date(2026, 11, 9, 10, 45).getTime()

    expect(obtenerEstadoVisible(programada, referencia - 1)).toBe(estado.PROGRAMADA)
    expect(obtenerEstadoVisible(programada, referencia)).toBe(estado.EN_HORARIO)
    expect(obtenerEstadoVisible(programada, fin - 1)).toBe(estado.EN_HORARIO)
    expect(obtenerEstadoVisible(programada, fin)).toBe(estado.PENDIENTE)
    expect(puedeAtenderCita(programada, referencia - 1)).toBe(false)
    expect(puedeAtenderCita(programada, fin)).toBe(true)
  })

  test('usa 30 minutos para citas antiguas y conserva los estados finales', () => {
    const antigua = cita('antigua', '2026-12-09T09:30')
    expect(obtenerEstadoVisible(antigua, referencia - 1)).toBe(estado.EN_HORARIO)
    expect(obtenerEstadoVisible(antigua, referencia)).toBe(estado.PENDIENTE)
    expect(obtenerEstadoVisible({ ...antigua, estado: 'ATENDIDA' }, referencia)).toBe(estado.ATENDIDA)
    expect(puedeAtenderCita({ ...antigua, estado: 'CANCELADA' }, referencia)).toBe(false)
    expect(obtenerEstadoVisible({ ...antigua, estado: 'CANCELADA' }, referencia)).toBe(estado.CANCELADA)
  })

  test.each([null, 'fecha inválida', '2026-02-31T09:00', '2026-12-09T12:99', '2026-12-09T10:00Z'])(
    'no habilita atención para una fecha inválida (%j)', (fechaHora) => {
      const invalida = cita('invalida', fechaHora)
      expect(intervaloCita(invalida)).toBeNull()
      expect(obtenerEstadoVisible(invalida, referencia)).toBe(estado.PROGRAMADA)
      expect(puedeAtenderCita(invalida, referencia)).toBe(false)
    }
  )

  test('ordena por prioridad y horario sin mutar las citas', () => {
    const registros = Object.freeze([
      cita('finalizada-antigua', '2026-12-07T09:00', 'ATENDIDA'),
      cita('pendiente-antigua', '2026-12-07T09:00'),
      cita('futura-tardia', '2026-12-09T13:00'),
      cita('en-horario', '2026-12-09T09:45'),
      cita('finalizada-reciente', '2026-12-09T15:00', 'CANCELADA'),
      cita('futura-cercana', '2026-12-09T11:00'),
      cita('pendiente-reciente', '2026-12-09T09:30'),
      cita('sin-fecha', null),
    ])
    const ordenado = ordenarCitas(registros, referencia)

    expect(ordenado.map(({ id }) => id)).toEqual([
      'en-horario', 'futura-cercana', 'futura-tardia',
      'pendiente-reciente', 'pendiente-antigua', 'finalizada-reciente', 'finalizada-antigua', 'sin-fecha',
    ])
    expect(registros[0].id).toBe('finalizada-antigua')
  })
})
