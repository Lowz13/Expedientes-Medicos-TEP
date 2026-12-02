import { useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/useAuth'
import './Header.css'

function Header({ title = 'Panel principal', userName, role }) {
  const navigate = useNavigate()
  const { cerrarSesion } = useAuth()

  function handleLogout() {
    cerrarSesion()
    navigate('/login', { replace: true })
  }

  return (
    <header className="medisync-header">
      <h1 className="medisync-header__title">
        {title}
      </h1>

      <div className="medisync-header__user">
        {userName && (
          <span className="medisync-header__name">
            {userName}
          </span>
        )}

        {role && (
          <span className="medisync-header__role">
            {role}
          </span>
        )}

        <button
          type="button"
          className="medisync-header__logout"
          onClick={handleLogout}
        >
          Cerrar sesión
        </button>
      </div>
    </header>
  )
}

export default Header