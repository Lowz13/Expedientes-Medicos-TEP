/**
 * @vitest-environment jsdom
 */
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { AuthProvider } from '../auth/AuthContext'
import { getCitas, obtenerCita } from '../services/citaService'
import { listarPacientes, listarTodosPacientes, obtenerDatosClinicosPaciente, obtenerPacientePorId } from '../services/pacienteService'
import { crearConsulta, getConsultas, recuperarCierreConsulta } from '../services/consultaService'
import AppRoutes from './AppRoutes'

vi.mock('../services/citaService', async (importar) => ({
  ...await importar(),
  getCitas: vi.fn(),
  obtenerCita: vi.fn(),
}))
vi.mock('../services/pacienteService', async (importar) => ({
  ...await importar(),
  listarPacientes: vi.fn(),
  listarTodosPacientes: vi.fn(),
  obtenerPacientePorId: vi.fn(),
  obtenerDatosClinicosPaciente: vi.fn(),
}))
vi.mock('../services/consultaService', async (importar) => ({
  ...await importar(),
  crearConsulta: vi.fn(),
  getConsultas: vi.fn(),
  recuperarCierreConsulta: vi.fn(),
}))

const paciente = {
  id: 'paciente-1', nombre: 'Ana', apellidoPaterno: 'Pérez', apellidoMaterno: 'Ruiz', activo: true,
  fechaNacimiento: '1990-01-01',
}
const cita = {
  id: 'cita-1', medicoId: 'medico-1', pacienteId: paciente.id, fechaHora: '2020-06-15T10:00',
  motivo: 'Control de prueba', duracionMinutos: 30, estado: 'PROGRAMADA',
}

function abrir(ruta, rol = 'MEDICO') {
  const token = `a.${btoa(JSON.stringify({ exp: 32503680000 }))}.b`
  sessionStorage.setItem('medisync_sesion', JSON.stringify({
    usuarioId: 'usuario-1', medicoId: 'medico-1', nombre: 'Médico de prueba', rol, token,
  }))
  render(
    <MemoryRouter initialEntries={[ruta]}>
      <AuthProvider><AppRoutes /></AuthProvider>
    </MemoryRouter>
  )
}

function captura() {
  fireEvent.change(screen.getByLabelText('Diagnóstico', { exact: false }), { target: { value: 'Diagnóstico de prueba' } })
  fireEvent.change(screen.getByLabelText('Tratamiento', { exact: false }), { target: { value: 'Tratamiento de prueba' } })
  fireEvent.click(screen.getByRole('button', { name: 'Guardar Consulta' }))
}

beforeEach(() => {
  vi.resetAllMocks()
  getCitas.mockResolvedValue([cita, { ...cita, id: 'futura', fechaHora: '2999-06-15T10:00' }])
  obtenerCita.mockResolvedValue(cita)
  listarPacientes.mockResolvedValue([paciente])
  listarTodosPacientes.mockResolvedValue([paciente])
  obtenerPacientePorId.mockResolvedValue(paciente)
  obtenerDatosClinicosPaciente.mockResolvedValue({ alergias: 'Sin alergias conocidas', antecedentes: null })
  crearConsulta.mockResolvedValue({ id: 'consulta-1' })
  getConsultas.mockResolvedValue([])
})

afterEach(() => {
  cleanup()
  sessionStorage.clear()
})

test('desde Agenda atiende la cita que ya empezó y bloquea el cambio de paciente', async () => {
  abrir('/agenda')
  const accion = await screen.findByRole('link', { name: 'Atender cita' })
  expect(screen.getAllByRole('link', { name: 'Atender cita' })).toHaveLength(1)
  fireEvent.click(accion)

  await screen.findByText(cita.motivo)
  expect(obtenerCita).toHaveBeenCalledWith(cita.id, expect.objectContaining({ signal: expect.anything() }))
  const selector = screen.getByRole('combobox', { name: 'Paciente' })
  expect(selector.value).toBe(paciente.id)
  expect(selector.disabled).toBe(true)
  expect(await screen.findByText('Sin alergias conocidas')).toBeTruthy()

  captura()
  expect(crearConsulta).toHaveBeenCalledWith(expect.objectContaining({
    citaId: cita.id, pacienteId: paciente.id, diagnostico: 'Diagnóstico de prueba',
  }))
  expect(await screen.findByText('Consulta registrada y cita marcada como atendida.')).toBeTruthy()
})

test('la consulta independiente conserva la selección libre y envía citaId nulo', async () => {
  abrir('/consultas')
  const selector = await screen.findByRole('combobox', { name: 'Paciente' })
  expect(selector.disabled).toBe(false)
  fireEvent.change(selector, { target: { value: paciente.id } })
  captura()

  expect(crearConsulta).toHaveBeenCalledWith(expect.objectContaining({ citaId: null, pacienteId: paciente.id }))
  expect(obtenerCita).not.toHaveBeenCalled()
  expect(await screen.findByText('Consulta registrada correctamente.')).toBeTruthy()
})

test('si falla el cierre conserva el diagnóstico y permite reintentar', async () => {
  crearConsulta.mockRejectedValueOnce({ response: { status: 503, data: { detail: 'Reintenta con los mismos datos' } } })
  abrir('/consultas?citaId=cita-1')
  await screen.findByRole('button', { name: 'Guardar Consulta' })
  captura()

  expect(await screen.findByRole('alert')).toHaveProperty('textContent', 'Reintenta con los mismos datos')
  expect(screen.getByLabelText('Diagnóstico', { exact: false }).value).toBe('Diagnóstico de prueba')
  fireEvent.click(screen.getByRole('button', { name: 'Guardar Consulta' }))
  expect(await screen.findByText('Consulta registrada y cita marcada como atendida.')).toBeTruthy()
  expect(crearConsulta).toHaveBeenCalledTimes(2)
})

test('al volver a Agenda recupera una consulta guardada sin llenar el formulario', async () => {
  obtenerCita.mockResolvedValue({ ...cita, cierrePendiente: true })
  recuperarCierreConsulta.mockResolvedValue(undefined)
  abrir('/agenda')
  fireEvent.click(await screen.findByRole('link', { name: 'Atender cita' }))

  const cerrar = await screen.findByRole('button', { name: 'Completar cierre' })
  expect(screen.queryByLabelText('Diagnóstico', { exact: false })).toBeNull()
  fireEvent.click(cerrar)

  expect(await screen.findByText('Cierre recuperado. La cita está atendida.')).toBeTruthy()
  expect(recuperarCierreConsulta).toHaveBeenCalledWith(cita.id)
  expect(crearConsulta).not.toHaveBeenCalled()
})

test('la cita atendida abre el historial limitado a su consulta vinculada', async () => {
  getCitas.mockResolvedValue([{ ...cita, estado: 'ATENDIDA' }])
  getConsultas.mockResolvedValue([
    { id: 'una', citaId: cita.id, diagnostico: 'Diagnóstico vinculado', archivos: [] },
    { id: 'otra', citaId: null, diagnostico: 'Diagnóstico independiente', archivos: [] },
  ])
  abrir('/agenda')
  fireEvent.click(await screen.findByRole('link', { name: 'Ver consulta vinculada' }))
  expect(await screen.findByText('Diagnóstico vinculado')).toBeTruthy()
  expect(screen.queryByText('Diagnóstico independiente')).toBeNull()

  fireEvent.click(screen.getByRole('button', { name: 'Ver historial completo' }))
  expect(screen.getByText('Diagnóstico independiente')).toBeTruthy()
})

test('al abrir una cita ajena no carga al paciente ni muestra el formulario', async () => {
  obtenerCita.mockRejectedValueOnce({ response: { status: 403 } })
  abrir('/consultas?citaId=cita-ajena')

  expect(await screen.findByRole('alert')).toHaveProperty(
    'textContent', 'No tienes autorización para realizar esta operación.'
  )
  expect(obtenerPacientePorId).not.toHaveBeenCalled()
  expect(screen.queryByRole('button', { name: 'Guardar Consulta' })).toBeNull()
})

test.each(['ADMIN', 'RECEPCIONISTA'])('el rol %s no puede abrir el formulario por URL', async (rol) => {
  abrir('/consultas?citaId=cita-1', rol)
  expect(await screen.findByRole('heading', { name: 'Acceso denegado' })).toBeTruthy()
  expect(obtenerCita).not.toHaveBeenCalled()
  expect(crearConsulta).not.toHaveBeenCalled()
})
