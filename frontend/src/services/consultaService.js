import apiClient from './apiClient'

// 1. Obtener el historial de un paciente específico
export async function getConsultas(pacienteId) {
  if (!pacienteId) throw new Error('Se requiere un pacienteId válido.')
  const response = await apiClient.get(`/consultas/paciente/${encodeURIComponent(pacienteId)}`)
  return response.data
}

// 2. Registrar una nueva consulta
export async function crearConsulta(consultaData) {
  const response = await apiClient.post('/consultas', consultaData)
  return response.data
}

// 3. Descargar el reporte PDF de una consulta
export async function descargarReportePdf(consultaId) {
  if (!consultaId) throw new Error('Se requiere un ID de consulta válido.')

  // Usamos encodeURIComponent para seguridad y responseType blob para archivos
  const response = await apiClient.get(`/consultas/${encodeURIComponent(consultaId)}/pdf`, {
    responseType: 'blob',
  })

  return response.data
}
export async function recuperarCierreConsulta(citaId) {
  await apiClient.patch(`/consultas/cita/${encodeURIComponent(citaId)}/cierre`)
}
