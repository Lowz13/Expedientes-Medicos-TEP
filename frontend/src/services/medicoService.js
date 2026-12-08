import apiClient from './apiClient'

const RUTA_MEDICOS = '/medicos'

// Obtener todos los médicos o filtrar por especialidad.
export async function listarMedicos(especialidad = '', { signal } = {}) {
  const respuesta = await apiClient.get(RUTA_MEDICOS, {
    signal,
    params: especialidad.trim()
      ? { especialidad: especialidad.trim() }
      : {},
  })

  return respuesta.data
}

// Consultar un médico por su ID.
export async function obtenerMedicoPorId(id) {
  const respuesta = await apiClient.get(
    `${RUTA_MEDICOS}/${encodeURIComponent(id)}`
  )

  return respuesta.data
}

// Registrar un médico junto con su cuenta de usuario.
// La contraseña se envía al backend, pero no se almacena
// en la lista de médicos del frontend.
export async function crearMedico(datos) {
  const respuesta = await apiClient.post(RUTA_MEDICOS, datos)

  return respuesta.data
}

// Actualizar los datos de un médico.
export async function actualizarMedico(id, datos) {
  const respuesta = await apiClient.put(
    `${RUTA_MEDICOS}/${encodeURIComponent(id)}`,
    datos
  )

  return respuesta.data
}

// Consultar médicos activos y suspendidos.
export async function listarTodosMedicos({ signal } = {}) {
  const respuesta = await apiClient.get(`${RUTA_MEDICOS}/todos`, { signal })
  return respuesta.data
}

// Suspender o reactivar un médico. Solo ADMIN.
export async function cambiarEstadoMedico(id, activo) {
  const respuesta = await apiClient.patch(
    `${RUTA_MEDICOS}/${encodeURIComponent(id)}/estado`,
    null,
    { params: { activo } }
  )

  return respuesta.data
}