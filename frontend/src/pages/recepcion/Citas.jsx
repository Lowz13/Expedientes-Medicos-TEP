import { useState, useCallback } from 'react'
import EstadoVisibleCita from '../../components/EstadoVisibleCita'
import useHoraCitas from '../../hooks/useHoraCitas'
import { ordenarCitas } from '../../utils/estadoCita'
import Table from '../../components/Table'
import CitaForm from '../../components/CitaForm'
import Input from '../../components/Input'
import Button from '../../components/Button'
import { getCitas, crearCita, cancelarCita } from '../../services/citaService'
import { listarPacientes, listarTodosPacientes } from '../../services/pacienteService'
import { listarMedicos, listarTodosMedicos } from '../../services/medicoService'
import { CalendarDays, CalendarPlus, CalendarX, Search } from 'lucide-react'
import { useAuth } from '../../auth/useAuth'
import useConsultaAlVolver from '../../hooks/useConsultaAlVolver'
import { formatearIntervaloCita } from '../../utils/formatoFecha'

function Citas() {
  const [errorGlobal, setErrorGlobal] = useState('')
  const [fecha, setFecha] = useState('')
  const [medico, setMedico] = useState('')
  const [mostrarFormulario, setMostrarFormulario] = useState(false)

  const { sesion } = useAuth()
  const esAdmin = sesion?.rol === 'ADMIN'
  const esMedico = sesion?.rol === 'MEDICO'

  const consultar = useCallback(async (signal) => {
    const consultaPacientes = esAdmin || esMedico
      ? listarTodosPacientes({ signal })
      : listarPacientes('', { signal })

    let consultaMedicos = []
    if (!esMedico) {
      consultaMedicos = esAdmin ? listarTodosMedicos({ signal }) : listarMedicos('', { signal })
    }

    const [citas, pacientes, medicos] = await Promise.all([
      getCitas({ signal }),
      consultaPacientes,
      consultaMedicos,
    ])
    return { citas, pacientes, medicos }
  }, [esAdmin, esMedico])

  const { datos, cargando, error, recargar, obtenerSignalDeVista } = useConsultaAlVolver(consultar)
  const { citas = [], pacientes = [], medicos = [] } = datos ?? {}

  const ahora = useHoraCitas(citas)

  function nombreMedicoDeSesion(cita) {
    return esMedico && cita.medicoId === sesion.medicoId ? sesion.nombre : ''
  }

  const citasFiltradas = citas.filter((cita) => {
    const cumpleFecha = !fecha || (typeof cita.fechaHora === 'string' && cita.fechaHora.startsWith(fecha))
    const medicoEncontrado = medicos.find(m => m.id === cita.medicoId)
    const nombreMedico = medicoEncontrado
      ? [medicoEncontrado.nombre, medicoEncontrado.apellidoPaterno, medicoEncontrado.apellidoMaterno]
          .filter(Boolean).join(' ')
      : nombreMedicoDeSesion(cita) || cita.medicoId || ''
    const cumpleMedico = nombreMedico.toLowerCase().includes(medico.trim().toLowerCase())

    return cumpleFecha && cumpleMedico
  })

  const handleGuardarCita = async (nuevaCita) => {
    const signal = obtenerSignalDeVista()
    try {
      await crearCita(nuevaCita)
      if (signal && !signal.aborted) {
        setErrorGlobal('')
        setMostrarFormulario(false)
        void recargar(true)
      }
      return { exito: true }
    } catch (err) {
      const estado = err.response?.status
      if (estado === 409 || estado === 400) {
        return {
          exito: false,
          actualizarDisponibilidad: true,
          mensaje: err.response.data?.detail || (estado === 409
            ? 'El médico o el paciente ya tiene una cita en ese horario. Selecciona otro horario.'
            : 'Revisa la fecha, el horario y los participantes de la cita.'),
        }
      } else if (estado === 401 || estado === 403) {
        return { exito: false, mensaje: 'No tienes permiso para registrar citas.' }
      } else {
        return { exito: false, mensaje: 'Error al registrar. Revisa tu conexión.' }
      }
    }
  }

  const handleCancelarCita = async (id) => {
    if (!window.confirm('¿Cancelar esta cita?')) return
    const signal = obtenerSignalDeVista()
    try {
      await cancelarCita(id)
      if (signal && !signal.aborted) {
        setErrorGlobal('')
        void recargar(true)
      }
    } catch (err) {
      if (signal && !signal.aborted) {
        setErrorGlobal(err.response?.data?.detail || 'Error al cancelar la cita.')
        if (err.response?.status === 409) void recargar(true)
      }
    }
  }

  const columnas = [
    { key: 'fechaHora', label: 'Fecha y horario', render: (fechaHora, cita) => formatearIntervaloCita(fechaHora, cita.duracionMinutos), },
    { 
      key: 'paciente',
      label: 'Paciente',
      render: (_, cita) => {
        const paciente = pacientes.find(p => p.id === cita.pacienteId)
        return paciente
          ? [paciente.nombre, paciente.apellidoPaterno, paciente.apellidoMaterno]
              .filter(Boolean)
              .join(' ')
          : `ID: ${cita.pacienteId}`
      }
    },
    { 
      key: 'medico',
      label: 'Médico',
      render: (_, cita) => {
        const medicoEncontrado = medicos.find(m => m.id === cita.medicoId)
        return medicoEncontrado
          ? [medicoEncontrado.nombre, medicoEncontrado.apellidoPaterno, medicoEncontrado.apellidoMaterno]
              .filter(Boolean)
              .join(' ')
          : nombreMedicoDeSesion(cita) || `ID: ${cita.medicoId}`
      }
    },
    { key: 'estado', label: 'Estado', render: (_, cita) => <EstadoVisibleCita cita={cita} ahora={ahora} /> },
    {
      key: 'acciones',
      label: 'Acciones',
      // Punto: Ocultar acciones para médicos
      render: (_, cita) => esMedico ? null : (
        <div style={{ display: 'flex', gap: '0.5rem' }}>
          {cita.estado === 'PROGRAMADA' && (
            <Button variant="secondary" icon={CalendarX} onClick={() => handleCancelarCita(cita.id)}>
              Cancelar
            </Button>
          )}
        </div>
      ),
    },
  ]

  return (
    <>
      <h2 style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
        <CalendarDays size={24} aria-hidden="true" />
        Gestión de Citas
      </h2>

      <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '1rem' }}>
        <div style={{ display: 'flex', gap: '1rem' }}>
          <Input id="filtroFecha" label="Filtrar por fecha" type="date" icon={CalendarDays} value={fecha} onChange={(e) => setFecha(e.target.value)} />
          <Input id="filtroMedico" label="Filtrar por médico" type="text" icon={Search} value={medico} onChange={(e) => setMedico(e.target.value)} />
        </div>
        {/* Punto: Ocultar botón de nueva cita para médicos */}
        {!esMedico && (
          <Button icon={CalendarPlus} onClick={() => {
            if (!mostrarFormulario) void recargar()
            setMostrarFormulario(!mostrarFormulario)
          }}>
            {mostrarFormulario ? 'Ocultar Formulario' : 'Nueva Cita'}
          </Button>
        )}
      </div>

      {errorGlobal && <p style={{ color: 'var(--color-error)' }}>{errorGlobal}</p>}
      {error && <p style={{ color: 'var(--color-error)' }}>Error al cargar las citas, pacientes o médicos.</p>}
      {mostrarFormulario && !esMedico && (
        <CitaForm
          pacientes={pacientes.filter((paciente) => paciente.activo)}
          medicos={medicos.filter((medico) => medico.activo)}
          cargandoDatos={cargando}
          datosDisponibles={Boolean(datos) && !error}
          onGuardar={handleGuardarCita}
          onCancelar={() => setMostrarFormulario(false)}
        />
      )}
      
      {cargando && !datos ? <p>Cargando...</p> : <Table columns={columnas} data={ordenarCitas(citasFiltradas, ahora)} emptyMessage="No hay citas" />}
    </>
  )
}

export default Citas