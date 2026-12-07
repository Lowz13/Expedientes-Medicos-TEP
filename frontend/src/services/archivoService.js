import apiClient from './apiClient'

const TIPOS_PERMITIDOS = [
  'image/jpeg',
  'image/png',
  'application/pdf',
]

export function validarArchivo(file) {
  if (!file || file.size === 0) {
    throw new Error('El archivo está vacío.')
  }

  if (!TIPOS_PERMITIDOS.includes(file.type)) {
    throw new Error('Solo se permiten archivos JPG, PNG y PDF.')
  }

  if (file.size > 5 * 1024 * 1024) {
    throw new Error('El archivo excede el límite de 5 MB.')
  }
}

export async function subirArchivo(file, consultaId, pacienteId) {
  validarArchivo(file)

  const formData = new FormData()

  formData.append('file', file)
  formData.append('consultaId', consultaId)
  formData.append('pacienteId', pacienteId)

  const respuesta = await apiClient.post('/archivos/subir', formData)

  return respuesta.data
}

export async function obtenerArchivo(fileName) {
  const respuesta = await apiClient.get(
    `/archivos/descargar/${encodeURIComponent(fileName)}`,
    { responseType: 'blob' }
  )

  return respuesta.data
}

export async function eliminarArchivo(consultaId, fileName) {
  await apiClient.delete(
    `/archivos/${encodeURIComponent(consultaId)}/${encodeURIComponent(fileName)}`
  )
}