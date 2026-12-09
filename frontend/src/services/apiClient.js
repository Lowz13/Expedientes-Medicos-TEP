import axios from 'axios'

const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_URL || 'http://localhost:8080/api',
  timeout: 15000,
})

apiClient.interceptors.request.use((config) => {
  const sesionGuardada = sessionStorage.getItem('medisync_sesion')

  if (!sesionGuardada) {
    return config
  }

  try {
    const sesion = JSON.parse(sesionGuardada)

    if (sesion?.token) {
      config.headers.Authorization = `Bearer ${sesion.token}`
    }
  } catch {
    sessionStorage.removeItem('medisync_sesion')
  }

  return config
})

export default apiClient