import { useEffect, useState } from 'react'
import { Menu, X } from 'lucide-react'
import { Outlet, useLocation, useMatch, useNavigate } from 'react-router-dom'
import Sidebar from '../components/Sidebar'
import Header from '../components/Header'
import { useAuth } from '../auth/useAuth'
import '../styles/layout.css'

const pageTitles = {
  '/': 'Panel principal',
  '/pacientes': 'Pacientes',
  '/medicos': 'Médicos',
  '/citas': 'Citas',
  '/agenda': 'Agenda médica',
  '/historial': 'Historial clínico',
  '/consultas': 'Consultas',
  '/usuarios': 'Gestión de usuarios',
}

function MainLayout() {
  const location = useLocation()
  const navigate = useNavigate()
  const estaEnAccesoDenegado = Boolean(useMatch('/acceso-denegado'))
  const { sesion, cerrarSesion } = useAuth()

  const [menuAbierto, setMenuAbierto] = useState(false)

  const role = sesion.rol
  const userName = sesion.nombre
  const title = estaEnAccesoDenegado ? 'MediSync' : pageTitles[location.pathname] || 'Página no encontrada'

  function navegar(ruta) {
    setMenuAbierto(false)
    navigate(ruta)
  }

  function handleLogout() {
    setMenuAbierto(false)
    cerrarSesion()
    navigate('/login', { replace: true })
  }

  useEffect(() => {
    if (!menuAbierto) return

    function cerrarConEscape(evento) {
      if (evento.key === 'Escape') {
        setMenuAbierto(false)
      }
    }

    document.addEventListener('keydown', cerrarConEscape)

    return () => {
      document.removeEventListener('keydown', cerrarConEscape)
    }
  }, [menuAbierto])

  return (
    <div className="medisync-layout">
      <button
        type="button"
        className="medisync-menu-toggle"
        onClick={() => setMenuAbierto((anterior) => !anterior)}
        aria-label={menuAbierto ? 'Cerrar menú' : 'Abrir menú'}
        aria-expanded={menuAbierto}
        aria-controls="medisync-menu-lateral"
      >
        {menuAbierto ? (
          <X size={24} aria-hidden="true" />
        ) : (
          <Menu size={24} aria-hidden="true" />
        )}
      </button>

      {menuAbierto && (
        <button
          type="button"
          className="medisync-menu-overlay"
          aria-label="Cerrar menú de navegación"
          onClick={() => setMenuAbierto(false)}
        />
      )}

      <div
        id="medisync-menu-lateral"
        className={`medisync-layout__sidebar ${
          menuAbierto ? 'medisync-layout__sidebar--open' : ''
        }`}
      >
        <Sidebar
          role={role}
          currentPath={location.pathname}
          onNavigate={navegar}
          onLogout={handleLogout}
        />
      </div>

      <div className="medisync-layout__content">
        <Header
          title={title}
          userName={userName}
          role={role}
        />

        <main className={`medisync-layout__main${estaEnAccesoDenegado ? ' medisync-layout__main--acceso-denegado' : ''}`}>
          <Outlet />
        </main>
      </div>
    </div>
  )
}

export default MainLayout