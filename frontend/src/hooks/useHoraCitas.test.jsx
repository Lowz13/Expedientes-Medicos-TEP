/**
 * @vitest-environment jsdom
 */
import { act, cleanup, renderHook } from '@testing-library/react'
import { afterEach, expect, test, vi } from 'vitest'
import useHoraCitas from './useHoraCitas'
import { estadoVisibleCita, obtenerEstadoVisible } from '../utils/estadoCita'

afterEach(() => {
  cleanup()
  vi.useRealTimers()
})

test('actualiza al llegar el inicio y el fin, y limpia la espera al desmontar', () => {
  vi.useFakeTimers()
  vi.setSystemTime(new Date(2026, 11, 9, 9, 59, 59))
  const cita = { fechaHora: '2026-12-09T10:00', estado: 'PROGRAMADA', duracionMinutos: 15 }
  const futura = { fechaHora: '2026-12-10T10:00', estado: 'PROGRAMADA' }
  const citas = [cita, futura]
  const { result, unmount } = renderHook(() => useHoraCitas(citas))

  expect(obtenerEstadoVisible(cita, result.current)).toBe(estadoVisibleCita.PROGRAMADA)
  act(() => vi.advanceTimersByTime(1000))
  expect(obtenerEstadoVisible(cita, result.current)).toBe(estadoVisibleCita.EN_HORARIO)
  act(() => vi.advanceTimersByTime(15 * 60 * 1000))
  expect(obtenerEstadoVisible(cita, result.current)).toBe(estadoVisibleCita.PENDIENTE)

  expect(vi.getTimerCount()).toBe(1)
  unmount()
  expect(vi.getTimerCount()).toBe(0)
})
