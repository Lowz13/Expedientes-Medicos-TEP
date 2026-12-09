import apiClient from './apiClient'

const RUTA_PACIENTES = '/pacientes'

// Obtener todos los pacientes o buscar por texto.
export async function listarPacientes(busqueda = '', { signal } = {}) {
  const respuesta = await apiClient.get(RUTA_PACIENTES, {
    signal,
    params: busqueda.trim() ? { busqueda: busqueda.trim() } : {},
  })

  return respuesta.data
}

// Consultar un paciente por su ID.
export async function obtenerPacientePorId(id, { signal } = {}) {
  const respuesta = await apiClient.get(
    `${RUTA_PACIENTES}/${encodeURIComponent(id)}`, { signal }
  )

  return respuesta.data
}

// Registrar un nuevo paciente.
export async function crearPaciente(datos) {
  const respuesta = await apiClient.post(RUTA_PACIENTES, datos)

  return respuesta.data
}

// Actualizar los datos de un paciente.
export async function actualizarPaciente(id, datos) {
  const respuesta = await apiClient.put(
    `${RUTA_PACIENTES}/${encodeURIComponent(id)}`,
    datos
  )

  return respuesta.data
}

// Consultar pacientes activos y suspendidos.
export async function listarTodosPacientes({ signal } = {}) {
  const respuesta = await apiClient.get(`${RUTA_PACIENTES}/todos`, { signal })
  return respuesta.data
}

// Suspender o reactivar un paciente. Solo ADMIN.
export async function cambiarEstadoPaciente(id, activo) {
  const respuesta = await apiClient.patch(
    `${RUTA_PACIENTES}/${encodeURIComponent(id)}/estado`,
    null,
    { params: { activo } }
  )

  return respuesta.data
}

export async function obtenerDatosClinicosPaciente(id, { signal } = {}) {
  const respuesta = await apiClient.get(
    `${RUTA_PACIENTES}/${encodeURIComponent(id)}/datos-clinicos`,
    { signal }
  )
  return respuesta.data
}
