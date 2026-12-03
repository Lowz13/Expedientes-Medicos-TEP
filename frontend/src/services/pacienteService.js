import apiClient from './apiClient'

const RUTA_PACIENTES = '/pacientes'

// Obtener todos los pacientes o buscar por texto.
export async function listarPacientes(busqueda = '') {
  const respuesta = await apiClient.get(RUTA_PACIENTES, {
    params: busqueda.trim() ? { busqueda: busqueda.trim() } : {},
  })

  return respuesta.data
}

// Consultar un paciente por su ID.
export async function obtenerPacientePorId(id) {
  const respuesta = await apiClient.get(
    `${RUTA_PACIENTES}/${encodeURIComponent(id)}`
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

// Eliminar un paciente. Solo el ADMIN tiene este permiso.
export async function eliminarPaciente(id) {
  await apiClient.delete(
    `${RUTA_PACIENTES}/${encodeURIComponent(id)}`
  )
}