import axios from 'axios'

const api = axios.create({
  baseURL: 'http://localhost:8080/api',
})

// Interceptor para inyectar el token automáticamente
api.interceptors.request.use((config) => {
  const sesionGuardada = sessionStorage.getItem('medisync_sesion')
  if (sesionGuardada) {
    try {
      const sesion = JSON.parse(sesionGuardada)
      if (sesion.token) {
        config.headers.Authorization = `Bearer ${sesion.token}`
      }
    } catch (e) {
      console.error('Error al leer la sesión', e)
    }
  }
  return config
})

// 1. Obtener el historial de consultas (del médico o del paciente)
export async function getConsultas(pacienteId = '') {
  const url = pacienteId ? `/consultas?pacienteId=${pacienteId}` : '/consultas'
  const response = await api.get(url)
  return response.data
}

// 2. Registrar una nueva consulta
export async function crearConsulta(consultaData) {
  const response = await api.post('/consultas', consultaData)
  return response.data
}