import axios from 'axios'

const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || 'http://localhost:8080/api',
})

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

// Punto 3: Simplificado, ya no recibe medicoId
export async function getCitas({ signal } = {}) {
  const response = await api.get('/citas', { signal, timeout: 15000 })
  return response.data
}

export async function obtenerCita(id, { signal } = {}) {
  const response = await api.get(`/citas/${encodeURIComponent(id)}`, { signal, timeout: 15000 })
  return response.data
}

export async function crearCita(citaData) {
  const response = await api.post('/citas', citaData)
  return response.data
}

export async function cancelarCita(id) {
  const response = await api.patch(`/citas/${id}/cancelar`)
  return response.data
}

export async function getDisponibilidad(parametros, { signal } = {}) {
  const response = await api.get('/citas/disponibilidad', {
    params: parametros,
    signal,
    timeout: 15000,
  })
  return response.data
}
