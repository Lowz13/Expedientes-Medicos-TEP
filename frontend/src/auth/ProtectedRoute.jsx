import { Navigate, Outlet } from 'react-router-dom'
import { useAuth } from './useAuth'
import { tokenExpirado } from './jwt'

function ProtectedRoute({ rolesPermitidos = [] }) {
  const { sesion } = useAuth()

  // 1. Verificar que exista una sesión vigente
  if (!sesion || tokenExpirado(sesion.token)) {
    return <Navigate to="/login" replace />
  }

  // 2. Comprobar si el usuario tiene permiso
  if (
    rolesPermitidos.length > 0 &&
    !rolesPermitidos.includes(sesion.rol)
  ) {
    return <Navigate to="/acceso-denegado" replace />
  }

  // 3. Mostrar la página autorizada
  return <Outlet />
}

export default ProtectedRoute