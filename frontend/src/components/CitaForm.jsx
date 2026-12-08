import { useCallback, useEffect, useRef, useState } from 'react'
import { CalendarPlus, X } from 'lucide-react'
import Input from './Input'
import Button from './Button'
import useConsultaAlVolver from '../hooks/useConsultaAlVolver'
import { getDisponibilidad } from '../services/citaService'
import { fechaLocal } from '../utils/formatoFecha'
import '../styles/horariosCitas.css'

const DURACIONES = [15, 30, 45, 60]

function nombreCompleto(persona) {
  return [persona.nombre, persona.apellidoPaterno, persona.apellidoMaterno].filter(Boolean).join(' ')
}

function OpcionesHorario({ datos, elegido, duracion, disabled, onElegir }) {
  if (!datos.horariosConfigurados) {
    return <p role="status">Este médico aún no tiene horarios laborales configurados. Contacta al administrador.</p>
  }

  if (!datos.jornada.length) {
    return <p role="status">El médico no tiene horario laboral para la fecha seleccionada.</p>
  }

  const descansos = datos.jornada.flatMap((intervalo, indice) => {
    const siguiente = datos.jornada[indice + 1]
    return siguiente && intervalo.horaFin < siguiente.horaInicio
      ? [`${intervalo.horaFin}–${siguiente.horaInicio}`]
      : []
  })

  return (
    <fieldset className="medisync-horario-dia" disabled={disabled}>
      <legend>Horario de la cita</legend>
      <p>Jornada laboral de {datos.jornada.map(({ horaInicio, horaFin }) => `${horaInicio}–${horaFin}`).join(', ')}</p>
      {descansos.length > 0 && <p>Descansos de {descansos.join(', ')}</p>}
      {datos.horarios.length > 0 && (
        <>
          <p>Los horarios ocupados o pasados están deshabilitados. El horario seleccionado se indica en el botón.</p>
          <div className="medisync-cita-horas">
            {datos.horarios.map((horario) => {
              const seleccionado = elegido?.inicio === horario.inicio
              return (
                <button
                  key={horario.inicio}
                  type="button"
                  className="medisync-cita-hora"
                  disabled={!horario.disponible}
                  aria-pressed={seleccionado}
                  onClick={() => onElegir(horario.inicio)}
                >
                  {horario.inicio.slice(11, 16)}
                  {seleccionado ? ' · Seleccionado' : !horario.disponible ? ` · ${horario.motivo}` : ''}
                </button>
              )
            })}
          </div>
        </>
      )}
      {!datos.horarios.some(({ disponible }) => disponible) && (
        <p role="status">No hay horarios disponibles para ese día con la duración seleccionada.</p>
      )}
      {elegido && <p role="status">Fin de la cita a las {elegido.fin.slice(11, 16)} · {duracion} min</p>}
    </fieldset>
  )
}

function CitaForm({ pacientes, medicos, cargandoDatos, datosDisponibles, onGuardar, onCancelar }) {
  const [pacienteId, setPacienteId] = useState('')
  const [medicoId, setMedicoId] = useState('')
  const [fecha, setFecha] = useState('')
  const [duracionMinutos, setDuracionMinutos] = useState(30)
  const [inicioElegido, setInicioElegido] = useState('')
  const [motivo, setMotivo] = useState('')
  const [error, setError] = useState('')
  const [guardando, setGuardando] = useState(false)
  const enviandoRef = useRef(false)
  const montadoRef = useRef(false)

  const pacienteDisponible = pacientes.some((paciente) => paciente.id === pacienteId)
  const medicoDisponible = medicos.some((medico) => medico.id === medicoId)
  const puedeConsultar = datosDisponibles && pacienteDisponible && medicoDisponible && Boolean(fecha)
  const consultar = useCallback(async (signal) => {
    if (!puedeConsultar) return null
    return getDisponibilidad({ medicoId, pacienteId, fecha, duracionMinutos }, { signal })
  }, [puedeConsultar, medicoId, pacienteId, fecha, duracionMinutos])

  const disponibilidad = useConsultaAlVolver(consultar)
  const elegido = disponibilidad.datos?.horarios.find((horario) =>
    horario.inicio === inicioElegido && horario.disponible
  )
  const camposBloqueados = guardando || cargandoDatos || !datosDisponibles
  const horariosActualizados = puedeConsultar && !disponibilidad.cargando && !disponibilidad.error

  useEffect(() => {
    montadoRef.current = true
    return () => { montadoRef.current = false }
  }, [])

  function cambiarCriterio(actualizar, valor) {
    actualizar(valor)
    setInicioElegido('')
    setError('')
  }

  async function handleSubmit(evento) {
    evento.preventDefault()
    if (camposBloqueados || !horariosActualizados || enviandoRef.current) return
    if (!elegido) {
      setError('Selecciona un horario disponible.')
      return
    }

    enviandoRef.current = true
    setGuardando(true)
    setError('')

    const respuesta = await onGuardar({
      pacienteId, medicoId, fechaHora: elegido.inicio, duracionMinutos, motivo: motivo.trim(),
    })
    if (!montadoRef.current) return

    if (!respuesta.exito) {
      setError(respuesta.mensaje)
      if (respuesta.actualizarDisponibilidad) {
        setInicioElegido('')
        disponibilidad.recargar(true)
      }
    }
    enviandoRef.current = false
    setGuardando(false)
  }

  return (
    <section
      aria-label="Registrar Nueva Cita"
      style={{ border: '1px solid var(--color-border)', padding: '1rem', marginBottom: '1rem', borderRadius: '8px', backgroundColor: 'var(--color-surface)' }}
    >
      <h3>Registrar Nueva Cita</h3>
      {cargandoDatos && <p role="status">Cargando pacientes y médicos...</p>}
      {error && <p className="medisync-horario-error" role="alert">{error}</p>}

      <form onSubmit={handleSubmit}>
        <div className="medisync-cita-campos">
          <label className="medisync-horario-campo">
            Paciente
            <select
              className="medisync-input"
              value={pacienteDisponible ? pacienteId : ''}
              disabled={camposBloqueados}
              onChange={(evento) => cambiarCriterio(setPacienteId, evento.target.value)}
              required
            >
              <option value="">Selecciona un paciente</option>
              {pacientes.map((paciente) => <option key={paciente.id} value={paciente.id}>{nombreCompleto(paciente)}</option>)}
            </select>
          </label>

          <label className="medisync-horario-campo">
            Médico
            <select
              className="medisync-input"
              value={medicoDisponible ? medicoId : ''}
              disabled={camposBloqueados}
              onChange={(evento) => cambiarCriterio(setMedicoId, evento.target.value)}
              required
            >
              <option value="">Selecciona un médico</option>
              {medicos.map((medico) => <option key={medico.id} value={medico.id}>{nombreCompleto(medico)}</option>)}
            </select>
          </label>

          <Input
            id="fechaCita"
            label="Fecha"
            type="date"
            min={fechaLocal()}
            value={fecha}
            disabled={camposBloqueados}
            onChange={(evento) => cambiarCriterio(setFecha, evento.target.value)}
            required
          />

          <label className="medisync-horario-campo">
            Duración
            <select
              className="medisync-input"
              value={duracionMinutos}
              disabled={camposBloqueados}
              onChange={(evento) => cambiarCriterio(setDuracionMinutos, Number(evento.target.value))}
            >
              {DURACIONES.map((minutos) => <option key={minutos} value={minutos}>{minutos} minutos</option>)}
            </select>
          </label>
        </div>

        {puedeConsultar && disponibilidad.cargando && <p role="status">Consultando disponibilidad...</p>}
        {puedeConsultar && disponibilidad.error && (
          <div>
            <p className="medisync-horario-error" role="alert">
              {disponibilidad.error.response?.data?.detail || 'No se pudo consultar la disponibilidad.'}
            </p>
            <Button variant="secondary" onClick={() => disponibilidad.recargar()}>Reintentar</Button>
          </div>
        )}
        {disponibilidad.datos && (
          <OpcionesHorario
            datos={disponibilidad.datos}
            elegido={elegido}
            duracion={duracionMinutos}
            disabled={camposBloqueados || !horariosActualizados}
            onElegir={setInicioElegido}
          />
        )}

        <Input
          id="motivo"
          label="Motivo de consulta"
          value={motivo}
          onChange={(evento) => setMotivo(evento.target.value)}
          disabled={guardando}
          placeholder="Ej. Consulta general"
        />
        <div className="medisync-intervalo">
          <Button type="submit" icon={CalendarPlus} disabled={camposBloqueados || !horariosActualizados || !elegido}>
            {guardando ? 'Guardando...' : 'Guardar'}
          </Button>
          <Button variant="secondary" icon={X} onClick={onCancelar} disabled={guardando}>Cerrar</Button>
        </div>
      </form>
    </section>
  )
}

export default CitaForm
