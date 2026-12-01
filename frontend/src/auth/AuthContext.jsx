import { useEffect, useState } from 'react'
import { tokenExpirado } from './jwt'
import { AuthContext } from './AuthContextValue'

const SESION_KEY = 'medisync_sesion'

function recuperarSesion() {
  try {
    const guardada = sessionStorage.getItem(SESION_KEY)

    if (!guardada) {
      return null
    }

    const datos = JSON.parse(guardada)

    if (tokenExpirado(datos.token)) {
      sessionStorage.removeItem(SESION_KEY)
      return null
    }

    return datos
  } catch {
    sessionStorage.removeItem(SESION_KEY)
    return null
  }
}

export function AuthProvider({ children }) {
  const [sesion, setSesion] = useState(recuperarSesion)

  function iniciarSesionLocal(datos) {
    if (tokenExpirado(datos.token)) {
      return false
    }

    const nuevaSesion = {
      usuarioId: datos.usuarioId,
      medicoId: datos.medicoId,
      nombre: datos.nombre,
      username: datos.username,
      rol: datos.rol,
      token: datos.token,
    }

    sessionStorage.setItem(SESION_KEY, JSON.stringify(nuevaSesion))
    setSesion(nuevaSesion)

    return true
  }

  function cerrarSesion() {
    sessionStorage.removeItem(SESION_KEY)
    setSesion(null)
  }

  useEffect(() => {
    if (!sesion) {
      return
    }

    const intervalo = setInterval(() => {
      if (tokenExpirado(sesion.token)) {
        sessionStorage.removeItem(SESION_KEY)
        setSesion(null)
      }
    }, 1000)

    return () => clearInterval(intervalo)
  }, [sesion])

  return (
    <AuthContext.Provider
      value={{ sesion, iniciarSesionLocal, cerrarSesion }}
    >
      {children}
    </AuthContext.Provider>
  )
}