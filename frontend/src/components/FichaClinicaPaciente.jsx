import { useId } from 'react'
import { ClipboardList, TriangleAlert } from 'lucide-react'
import useDatosClinicosPaciente from '../hooks/useDatosClinicosPaciente'
import { fechaLocal } from '../utils/formatoFecha'
import '../styles/gestionEstados.css'
import './FichaClinicaPaciente.css'

function edadEnAnios(fechaNacimiento) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(fechaNacimiento ?? '')) return null

  const fecha = new Date(`${fechaNacimiento}T00:00:00Z`)
  if (Number.isNaN(fecha.getTime()) || fecha.toISOString().slice(0, 10) !== fechaNacimiento) return null

  const hoy = fechaLocal()
  if (fechaNacimiento > hoy) return null
  const edad = Number(hoy.slice(0, 4)) - Number(fechaNacimiento.slice(0, 4))
  return hoy.slice(5) < fechaNacimiento.slice(5) ? edad - 1 : edad
}

function FichaClinicaPaciente({ paciente }) {
  const tituloId = useId()
  const { datos, cargando, error } = useDatosClinicosPaciente(paciente.id)
  const edad = edadEnAnios(paciente.fechaNacimiento)
  const nombre = [paciente.nombre, paciente.apellidoPaterno, paciente.apellidoMaterno].filter(Boolean).join(' ')

  return (
    <section className="ficha-clinica" aria-labelledby={tituloId}>
      <h3 id={tituloId}>Información clínica</h3>
      <div className="ficha-clinica-identidad">
        <strong>{nombre}</strong>
        <span>ID {paciente.id}</span>
        {edad !== null && <span>{edad} {edad === 1 ? 'año' : 'años'}</span>}
        <span className={`estado-registro ${paciente.activo ? 'activo' : 'suspendido'}`}>
          {paciente.activo ? 'Activo' : 'Suspendido'}
        </span>
      </div>
      {cargando && <p role="status">Cargando información clínica…</p>}
      {error && <p role="alert">{error}</p>}
      {datos && (
        <div className="ficha-clinica-tarjetas">
          <div className="ficha-clinica-tarjeta ficha-clinica-alergias">
            <h4><TriangleAlert size={18} aria-hidden="true" /> Alergias</h4>
            <p>{datos.alergias?.trim() || 'Sin información registrada'}</p>
          </div>
          <div className="ficha-clinica-tarjeta">
            <h4><ClipboardList size={18} aria-hidden="true" /> Antecedentes médicos</h4>
            <p>{datos.antecedentes?.trim() || 'Sin información registrada'}</p>
          </div>
        </div>
      )}
    </section>
  )
}

export default FichaClinicaPaciente
