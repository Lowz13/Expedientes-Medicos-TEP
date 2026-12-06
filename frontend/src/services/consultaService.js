import apiClient from './apiClient'

// 1. Obtener el historial de un paciente específico
export async function getConsultas(pacienteId) {
  if (!pacienteId) {
    throw new Error('Se requiere un pacienteId válido.')
  }
  // Usamos el endpoint exacto que indicó la revisora
  const response = await apiClient.get(`/consultas/paciente/${encodeURIComponent(pacienteId)}`)
  return response.data
}

// 2. Registrar una nueva consulta
export async function crearConsulta(consultaData) {
  const response = await apiClient.post('/consultas', consultaData)
  return response.data
}