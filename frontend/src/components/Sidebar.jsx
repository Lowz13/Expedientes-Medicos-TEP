import {LayoutDashboard,UsersRound,Stethoscope,CalendarDays,UserCog,CalendarClock,ClipboardList,FilePlus2} from 'lucide-react'
import './Sidebar.css'

const menuItems = {
  ADMIN: [
    { label: 'Panel principal', path: '/', icon: LayoutDashboard },
    { label: 'Pacientes', path: '/pacientes', icon: UsersRound },
    { label: 'Médicos', path: '/medicos', icon: Stethoscope },
    { label: 'Citas', path: '/citas', icon: CalendarDays },
    { label: 'Usuarios', path: '/usuarios', icon: UserCog },
  ],
  RECEPCIONISTA: [
    { label: 'Panel principal', path: '/', icon: LayoutDashboard },
    { label: 'Pacientes', path: '/pacientes', icon: UsersRound },
    { label: 'Médicos', path: '/medicos', icon: Stethoscope },
    { label: 'Citas', path: '/citas', icon: CalendarDays },
  ],
  MEDICO: [
    { label: 'Panel principal', path: '/', icon: LayoutDashboard },
    { label: 'Agenda', path: '/agenda', icon: CalendarClock },
    { label: 'Historial clínico', path: '/historial', icon: ClipboardList },
    { label: 'Consultas', path: '/consultas', icon: FilePlus2 },
  ],
}

function Sidebar({ role = 'RECEPCIONISTA', currentPath = '/', onNavigate }) {
  const items = menuItems[role] ?? []

  return (
    <aside className="medisync-sidebar">
      <div className="medisync-sidebar__brand">
        <span className="medisync-sidebar__brand-name">MediSync</span>
        <span className="medisync-sidebar__brand-subtitle">
          Gestión Clínica
        </span>
      </div>

      <nav className="medisync-sidebar__nav" aria-label="Menú principal">
        {items.map((item) => {
          const Icon = item.icon
          const activo = currentPath === item.path

          return (
            <button
              key={item.path}
              type="button"
              className={`medisync-sidebar__item ${
                activo ? 'medisync-sidebar__item--active' : ''
              }`}
              aria-current={activo ? 'page' : undefined}
              onClick={() => onNavigate?.(item.path)}
            >
              <Icon
                size={18}
                className="medisync-sidebar__icon"
                aria-hidden="true"
              />
              <span>{item.label}</span>
            </button>
          )
        })}
      </nav>
    </aside>
  )
}

export default Sidebar