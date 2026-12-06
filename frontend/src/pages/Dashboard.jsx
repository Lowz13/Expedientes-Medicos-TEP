import { Link } from 'react-router-dom'
import {
  HeartPulse,
  UsersRound,
  Stethoscope,
  CalendarDays,
  UserCog,
  CalendarClock,
  ClipboardList,
  FilePlus2,
  ArrowUpRight,
} from 'lucide-react'
import { useAuth } from '../auth/useAuth'
import './Dashboard.css'

const accesosPorRol = {
  ADMIN: [
    { titulo: 'Pacientes', descripcion: 'Consulta y administra pacientes', ruta: '/pacientes', icono: UsersRound },
    { titulo: 'Médicos', descripcion: 'Gestiona el personal médico', ruta: '/medicos', icono: Stethoscope },
    { titulo: 'Citas', descripcion: 'Organiza las citas de la clínica', ruta: '/citas', icono: CalendarDays },
    { titulo: 'Usuarios', descripcion: 'Administra las cuentas del sistema', ruta: '/usuarios', icono: UserCog },
  ],
  RECEPCIONISTA: [
    { titulo: 'Pacientes', descripcion: 'Consulta y registra pacientes', ruta: '/pacientes', icono: UsersRound },
    { titulo: 'Médicos', descripcion: 'Consulta el personal médico', ruta: '/medicos', icono: Stethoscope },
    { titulo: 'Citas', descripcion: 'Programa y consulta citas', ruta: '/citas', icono: CalendarDays },
  ],
  MEDICO: [
    { titulo: 'Mi agenda', descripcion: 'Revisa tus citas programadas', ruta: '/agenda', icono: CalendarClock },
    { titulo: 'Historial clínico', descripcion: 'Consulta expedientes clínicos', ruta: '/historial', icono: ClipboardList },
    { titulo: 'Nueva consulta', descripcion: 'Accede al registro de consultas', ruta: '/consultas', icono: FilePlus2 },
  ],
}

const nombresRol = {
  ADMIN: 'Administración',
  RECEPCIONISTA: 'Recepción',
  MEDICO: 'Personal médico',
}

function Dashboard() {
  const { sesion } = useAuth()

  const nombre = sesion?.nombre?.trim() || sesion?.username || 'Usuario'
  const rol = sesion?.rol
  const accesos = accesosPorRol[rol] || []

  return (
    <section className="dashboard">
      <div className="dashboard__hero">
        <div className="dashboard__brand">
          <div className="dashboard__brand-icon">
            <HeartPulse size={30} aria-hidden="true" />
          </div>

          <div>
            <span className="dashboard__brand-name">MediSync</span>
            <span className="dashboard__brand-subtitle">
              Gestión clínica inteligente
            </span>
          </div>
        </div>

        <div className="dashboard__welcome">
          <span className="dashboard__eyebrow">
            {nombresRol[rol] || 'Panel principal'}
          </span>

          <h2>¡Hola, {nombre}!</h2>

          <p>
            Bienvenido a tu espacio de trabajo.
            Accede fácilmente a las herramientas de tu jornada.
          </p>
        </div>

        <HeartPulse
          className="dashboard__decoration"
          size={180}
          strokeWidth={1}
          aria-hidden="true"
        />
      </div>

      <div className="dashboard__section-heading">
        <div>
          <h3>Accesos rápidos</h3>
          <p>Selecciona el módulo en el que deseas trabajar.</p>
        </div>
      </div>

      <div className="dashboard__grid">
        {accesos.map(({ titulo, descripcion, ruta, icono: Icono }) => (
          <Link
            key={ruta}
            to={ruta}
            className="dashboard__card"
          >
            <div className="dashboard__card-top">
              <div className="dashboard__card-icon">
                <Icono size={26} aria-hidden="true" />
              </div>

              <ArrowUpRight
                size={20}
                className="dashboard__card-arrow"
                aria-hidden="true"
              />
            </div>

            <h4>{titulo}</h4>
            <p>{descripcion}</p>
          </Link>
        ))}
      </div>

      <div className="dashboard__footer">
        <HeartPulse size={18} aria-hidden="true" />
        <span>MediSync · Cuidando la organización de tu clínica</span>
      </div>
    </section>
  )
}

export default Dashboard