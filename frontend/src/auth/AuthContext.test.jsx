
/**
 * @vitest-environment jsdom
 */

import { afterEach, expect, test, vi } from 'vitest'
import { act, cleanup, renderHook } from '@testing-library/react'
import { AuthProvider } from './AuthContext'
import { useAuth } from './useAuth'

afterEach(() => {
  cleanup()
  vi.useRealTimers()
  sessionStorage.clear()
})

test('cierra la sesión automáticamente cuando vence el JWT', () => {
  vi.useFakeTimers()

  const expiracion = Math.floor(Date.now() / 1000) + 2

  const contenido = btoa(JSON.stringify({
    exp: expiracion,
  }))

  const tokenPrueba = `cabecera.${contenido}.firma`

  const { result } = renderHook(() => useAuth(), {
    wrapper: AuthProvider,
  })

  act(() => {
    result.current.iniciarSesionLocal({
      usuarioId: 'usuario-prueba',
      nombre: 'Usuario de prueba',
      username: 'medico_prueba',
      rol: 'MEDICO',
      token: tokenPrueba,
    })
  })

  expect(result.current.sesion).not.toBeNull()
  expect(sessionStorage.getItem('medisync_sesion')).not.toBeNull()

  act(() => {
    vi.advanceTimersByTime(3000)
  })

  expect(result.current.sesion).toBeNull()
  expect(sessionStorage.getItem('medisync_sesion')).toBeNull()
})
