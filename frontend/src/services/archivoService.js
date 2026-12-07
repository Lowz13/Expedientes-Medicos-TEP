import apiClient from './apiClient'

// Tipos de archivo permitidos (Criterio de aceptación)
const TIPOS_PERMITIDOS = ['image/jpeg', 'image/png', 'application/pdf']

export function validarArchivo(file) {
  if (!TIPOS_PERMITIDOS.includes(file.type)) {
    throw new Error('Tipo de archivo no admitido. Solo se permiten imágenes JPG/PNG o PDF.')
  }
  // Límite de 5MB
  if (file.size > 5 * 1024 * 1024) {
    throw new Error('El archivo excede el límite de 5MB.')
  }
  return true
}

// 1. Subir un archivo vinculado a una consulta o paciente
export async function subirArchivo(file, consultaId, pacienteId) {
  validarArchivo(file)

  const formData = new FormData()
  formData.append('archivo', file)
  
  if (consultaId) formData.append('consultaId', consultaId)
  if (pacienteId) formData.append('pacienteId', pacienteId)

  const response = await apiClient.post('/archivos/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
  return response.data
}

// 2. Obtener el archivo (por su ID)
export async function obtenerArchivo(id) {
  const response = await apiClient.get(`/archivos/${id}`, { responseType: 'blob' })
  return response.data
}