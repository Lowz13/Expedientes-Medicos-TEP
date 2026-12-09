/**
 * @vitest-environment jsdom
 */

import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter, useLocation } from 'react-router-dom'
import { afterEach, expect, test, vi } from 'vitest'
import { AuthProvider } from '../auth/AuthContext'
import AppRoutes from './AppRoutes'

vi.mock('../pages/admin/Usuarios', () => ({
  default: () => <h2>Gestión de usuarios de prueba</h2>,
}))

const SESION_KEY = 'medisync_sesion'

function registrarSesion(rol, { vencida = false, tokenInvalido = false } = {}) {
  const exp = Math.floor(Date.now() / 1000) + (vencida ? -60 : 3600)
  const token = tokenInvalido ? 'token-invalido' : `cabecera.${btoa(JSON.stringify({ exp }))}.firma`
  const sesion = { usuarioId: 'usuario-prueba', nombre: 'Personal de prueba', rol, token }
  const valor = JSON.stringify(sesion)
  sessionStorage.setItem(SESION_KEY, valor)
  return valor
}

function RutaActual() {
  const { pathname } = useLocation()
  return <span data-testid="ruta-actual">{pathname}</span>
}

function abrirRuta(ruta) {
  return render(
    <MemoryRouter initialEntries={[ruta]}>
      <AuthProvider>
        <AppRoutes />
        <RutaActual />
      </AuthProvider>
    </MemoryRouter>
  )
}

afterEach(() => {
  cleanup()
  sessionStorage.clear()
})

test('permite al administrador llegar directamente a Usuarios', async () => {
  registrarSesion('ADMIN')
  abrirRuta('/usuarios')

  expect(await screen.findByRole('heading', { name: 'Gestión de usuarios de prueba' })).toBeTruthy()
  expect(screen.getByTestId('ruta-actual').textContent).toBe('/usuarios')
})

test.each(['MEDICO', 'RECEPCIONISTA'])('bloquea Usuarios para %s y conserva su sesión', async (rol) => {
  const sesion = registrarSesion(rol)
  abrirRuta('/usuarios')

  const titulo = await screen.findByRole('heading', { name: 'Acceso denegado' })
  expect(screen.getByText('403')).toBeTruthy()
  expect(screen.getByTestId('ruta-actual').textContent).toBe('/acceso-denegado')
  expect(screen.queryByRole('heading', { name: 'Gestión de usuarios de prueba' })).toBeNull()
  expect(document.activeElement).toBe(titulo)
  expect(sessionStorage.getItem(SESION_KEY)).toBe(sesion)
})

test.each(['/usuarios', '/acceso-denegado'])('envía a login al visitante sin sesión en %s', async (ruta) => {
  abrirRuta(ruta)

  expect(await screen.findByRole('heading', { name: 'Iniciar sesión' })).toBeTruthy()
  expect(screen.getByTestId('ruta-actual').textContent).toBe('/login')
  expect(screen.queryByRole('heading', { name: 'Acceso denegado' })).toBeNull()
})

test.each([{ vencida: true }, { tokenInvalido: true }])('envía a login si la sesión local no es válida (%j)', async (opciones) => {
  registrarSesion('RECEPCIONISTA', opciones)
  abrirRuta('/usuarios')

  expect(await screen.findByRole('heading', { name: 'Iniciar sesión' })).toBeTruthy()
  expect(screen.getByTestId('ruta-actual').textContent).toBe('/login')
  expect(sessionStorage.getItem(SESION_KEY)).toBeNull()
})

test.each(['ADMIN', 'MEDICO', 'RECEPCIONISTA'])('permite abrir el 403 directamente con el rol %s', async (rol) => {
  registrarSesion(rol)
  abrirRuta('/acceso-denegado')

  expect(await screen.findByRole('heading', { name: 'Acceso denegado' })).toBeTruthy()
  expect(screen.getByTestId('ruta-actual').textContent).toBe('/acceso-denegado')
})

test('el botón lleva al dashboard aun al abrir el 403 sin una página previa', async () => {
  const sesion = registrarSesion('ADMIN')
  abrirRuta('/acceso-denegado')

  fireEvent.click(await screen.findByRole('button', { name: 'Volver al dashboard' }))

  expect(await screen.findByRole('heading', { name: '¡Hola, Personal de prueba!' })).toBeTruthy()
  expect(screen.getByTestId('ruta-actual').textContent).toBe('/')
  expect(sessionStorage.getItem(SESION_KEY)).toBe(sesion)
})

test('una ruta inexistente muestra el 404 para un usuario autenticado', async () => {
  registrarSesion('ADMIN')
  abrirRuta('/seccion-inexistente')

  expect(await screen.findByRole('heading', { name: '404 - Página no encontrada' })).toBeTruthy()
  expect(screen.getByTestId('ruta-actual').textContent).toBe('/seccion-inexistente')
})
