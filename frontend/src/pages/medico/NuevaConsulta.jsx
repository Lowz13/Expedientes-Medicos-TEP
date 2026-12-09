import { Fragment, useEffect, useRef, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import Button from '../../components/Button'
import ConsultaForm from '../../components/ConsultaForm'
import FichaClinicaPaciente from '../../components/FichaClinicaPaciente'
import { obtenerCita } from '../../services/citaService'
import { listarPacientes, obtenerPacientePorId } from '../../services/pacienteService'
import { crearConsulta, recuperarCierreConsulta } from '../../services/consultaService'
import { puedeAtenderCita } from '../../utils/estadoCita'
import { formatearIntervaloCita } from '../../utils/formatoFecha'

function nombreCompleto(paciente) {
  return [paciente.nombre, paciente.apellidoPaterno, paciente.apellidoMaterno].filter(Boolean).join(' ')
}

function mensajeError(error, alternativo) {
  if ([401, 403].includes(error.response?.status)) return 'No tienes autorización para realizar esta operación.'
  return error.response?.data?.detail || alternativo
}

async function cargarContexto(citaId, signal) {
  if (citaId === null) return { pacientes: await listarPacientes('', { signal }) }

  // Este endpoint verifica que el médico autenticado sea el titular de la cita.
  const cita = await obtenerCita(citaId, { signal })
  if (cita.estado === 'ATENDIDA') return { cita, atendida: true }
  if (!puedeAtenderCita(cita, Date.now())) {
    return { cita, error: cita.estado === 'CANCELADA'
      ? 'La cita está cancelada y no puede atenderse.'
      : 'Solo puedes atender la cita a partir de su hora de inicio.' }
  }
  if (cita.cierrePendiente) return { cita, cierrePendiente: true }
  const paciente = await obtenerPacientePorId(cita.pacienteId, { signal })
  return { cita, pacientes: [paciente] }
}

function FormularioNuevaConsulta({ citaId }) {
  const navigate = useNavigate()
  const vistaRef = useRef(null)
  const [contexto, setContexto] = useState(null)
  const [pacienteId, setPacienteId] = useState('')
  const [recuperando, setRecuperando] = useState(false)
  const [errorCierre, setErrorCierre] = useState('')
  const cierreEnCurso = useRef(false)

  useEffect(() => {
    const vista = new AbortController()
    vistaRef.current = vista
    const { signal } = vista
    void cargarContexto(citaId, signal).then(
      (datos) => {
        if (!signal.aborted) setContexto(datos)
      },
      (error) => {
        if (!signal.aborted) setContexto({
          error: mensajeError(error, citaId === null
            ? 'Error al cargar la lista de pacientes.'
            : 'No se pudo cargar la cita o su paciente. Verifica que el paciente siga activo.'),
        })
      }
    )

    return () => vista.abort()
  }, [citaId])

  const cita = contexto?.cita
  const pacientes = contexto?.pacientes ?? []
  const seleccionado = cita?.pacienteId ?? pacienteId
  const pacienteSeleccionado = pacientes.find((paciente) => paciente.id === seleccionado)

  async function guardar(datos) {
    const signal = vistaRef.current?.signal
    try {
      await crearConsulta({ ...datos, citaId: cita?.id ?? null })
      if (signal && !signal.aborted) {
        navigate('/historial', {
          state: {
            pacienteId: seleccionado,
            citaId: cita?.id,
            mensajeExito: cita
              ? 'Consulta registrada y cita marcada como atendida.'
              : 'Consulta registrada correctamente.',
          },
          replace: true,
        })
      }
      return null
    } catch (error) {
      return mensajeError(error, 'Error al guardar la consulta. Revisa tu conexión e inténtalo de nuevo.')
    }
  }

  async function recuperarCierre() {
    const signal = vistaRef.current?.signal
    if (!signal || signal.aborted || cierreEnCurso.current) return

    cierreEnCurso.current = true
    setRecuperando(true)
    setErrorCierre('')
    try {
      await recuperarCierreConsulta(cita.id)
      if (!signal.aborted) {
        navigate('/historial', {
          state: { pacienteId: cita.pacienteId, citaId: cita.id, mensajeExito: 'Cierre recuperado. La cita está atendida.' },
          replace: true,
        })
      }
    } catch (error) {
      if (!signal.aborted) setErrorCierre(mensajeError(error, 'No se pudo completar el cierre. Inténtalo nuevamente.'))
    } finally {
      cierreEnCurso.current = false
      if (!signal.aborted) setRecuperando(false)
    }
  }

  return (
    <>
      <h2>Nueva Consulta Médica</h2>
      {!contexto && <p role="status">{citaId === null ? 'Cargando pacientes…' : 'Cargando cita…'}</p>}
      {contexto?.error && <p role="alert" style={{ color: 'var(--color-error)' }}>{contexto.error}</p>}
      {contexto?.atendida && (
        <p>Esta cita ya está atendida. <Link to="/historial" state={{ pacienteId: cita.pacienteId, citaId: cita.id }}>
          Ver consulta vinculada
        </Link></p>
      )}
      {contexto?.cierrePendiente && (
        <section aria-label="Cierre pendiente">
          <p>La consulta ya está guardada. Puedes completar el cierre de la cita con los datos registrados.</p>
          {errorCierre && <p role="alert">{errorCierre}</p>}
          <Button onClick={recuperarCierre} disabled={recuperando}>
            {recuperando ? 'Completando cierre…' : 'Completar cierre'}
          </Button>
        </section>
      )}
      {contexto?.pacientes && (
        <>
          <div style={{ marginBottom: '1.5rem', maxWidth: '400px' }}>
            <label htmlFor="pacienteSelect">Paciente</label>
            <select
              id="pacienteSelect"
              value={seleccionado}
              disabled={Boolean(cita)}
              onChange={(evento) => setPacienteId(evento.target.value)}
              className="medisync-input"
            >
              <option value="">Elige un paciente</option>
              {pacientes.map((paciente) => (
                <option key={paciente.id} value={paciente.id}>{nombreCompleto(paciente)}</option>
              ))}
            </select>
          </div>
          {cita && (
            <dl>
              <dt>Horario de la cita</dt><dd>{formatearIntervaloCita(cita.fechaHora, cita.duracionMinutos)}</dd>
              <dt>Motivo de la cita</dt><dd>{cita.motivo || 'Sin motivo registrado'}</dd>
            </dl>
          )}
          {pacienteSeleccionado ? (
            <Fragment key={pacienteSeleccionado.id}>
              <FichaClinicaPaciente paciente={pacienteSeleccionado} />
              <ConsultaForm
                pacienteId={seleccionado}
                onGuardar={guardar}
                onCancelar={() => navigate('/agenda')}
              />
            </Fragment>
          ) : (
            <p>Selecciona un paciente para habilitar el formulario de consulta.</p>
          )}
        </>
      )}
      {(contexto?.error || contexto?.atendida || contexto?.cierrePendiente) && <Link to="/agenda">Volver a Agenda</Link>}
    </>
  )
}

export default function NuevaConsulta() {
  const [parametros] = useSearchParams()
  const citaId = parametros.get('citaId')
  return <FormularioNuevaConsulta key={citaId ?? 'consulta-independiente'} citaId={citaId} />
}
