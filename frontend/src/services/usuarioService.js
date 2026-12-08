import apiClient from './apiClient'

const RUTA = '/usuarios'

export async function listarUsuarios({ signal } = {}) {
  const respuesta = await apiClient.get(RUTA, { params: { incluirSuspendidos: true }, signal })
  return respuesta.data
}

export async function crearUsuario(datos) {
  const respuesta = await apiClient.post(RUTA, datos)
  return respuesta.data
}

export async function actualizarUsuario(id, datos) {
  const respuesta = await apiClient.put(`${RUTA}/${encodeURIComponent(id)}`, datos)
  return respuesta.data
}

export async function cambiarEstadoUsuario(id, activo) {
  const respuesta = await apiClient.patch(`${RUTA}/${encodeURIComponent(id)}/estado`, { activo })
  return respuesta.data
}

export async function restablecerPasswordUsuario(id, password) {
  await apiClient.patch(`${RUTA}/${encodeURIComponent(id)}/password`, { password })
}
