import { useState, useEffect } from 'react'
import Table from '../../components/Table'
import CitaForm from '../../components/CitaForm'
import Input from '../../components/Input'
import Button from '../../components/Button'
import { getCitas, crearCita, cancelarCita } from '../../services/citaService'
import { listarPacientes } from '../../services/pacienteService'
import { listarMedicos } from '../../services/medicoService'
import { CalendarDays, CalendarPlus, CalendarX, Search } from 'lucide-react'
import { formatearFechaHora } from '../../utils/formatoFecha'

function Citas() {
  const [citas, setCitas] = useState([])
  const [pacientes, setPacientes] = useState([])
  const [medicos, setMedicos] = useState([])
  const [cargando, setCargando] = useState(true)
  const [errorGlobal, setErrorGlobal] = useState('')
  const [fecha, setFecha] = useState('')
  const [medico, setMedico] = useState('')
  const [mostrarFormulario, setMostrarFormulario] = useState(false)

  // Recuperamos la validación del rol
  const sesion = JSON.parse(sessionStorage.getItem('medisync_sesion') || '{}')
  const esMedico = sesion.rol === 'MEDICO'

  useEffect(() => {
    let activo = true;
    const cargarInicial = async () => {
      try {
        const [datosCitas, datosPacientes, datosMedicos] = await Promise.all([
          getCitas(),
          listarPacientes(),
          listarMedicos()
        ])

        if (activo) {
          setCitas(datosCitas)
          setPacientes(datosPacientes)
          setMedicos(datosMedicos)
        }
      } catch {
        if (activo) setErrorGlobal('Error al cargar las citas, pacientes o médicos.')
      } finally {
        if (activo) setCargando(false)
      }
    }
    cargarInicial()
    return () => { activo = false }
  }, [])

  const cargarCitas = async () => {
    try {
      const data = await getCitas()
      setCitas(data)
    } catch {
      setErrorGlobal('Error al recargar las citas.')
    }
  }

  const citasFiltradas = citas.filter((cita) => {
    const cumpleFecha = !fecha || cita.fechaHora.startsWith(fecha)
    const medicoEncontrado = medicos.find(m => m.id === cita.medicoId)
    const nombreMedico = medicoEncontrado
      ? [medicoEncontrado.nombre, medicoEncontrado.apellidoPaterno, medicoEncontrado.apellidoMaterno]
          .filter(Boolean).join(' ')
      : cita.medicoId || ''
    const cumpleMedico = nombreMedico.toLowerCase().includes(medico.trim().toLowerCase())

    return cumpleFecha && cumpleMedico
  })

  const handleGuardarCita = async (nuevaCita) => {
    try {
      await crearCita(nuevaCita)
      await cargarCitas()
      setMostrarFormulario(false)
      return { exito: true }
    } catch (err) {
      if (err.response?.status === 409) {
        return { exito: false, mensaje: 'Conflicto de horario: el médico ya tiene una cita en ese horario.' }
      } else if (err.response?.status === 401 || err.response?.status === 403) {
        return { exito: false, mensaje: 'No tienes permiso para registrar citas.' }
      } else {
        return { exito: false, mensaje: 'Error al registrar. Revisa tu conexión.' }
      }
    }
  }

  const handleCancelarCita = async (id) => {
    if (!window.confirm('¿Cancelar esta cita?')) return
    try {
      await cancelarCita(id)
      await cargarCitas()
    } catch {
      setErrorGlobal('Error al cancelar la cita.')
    }
  }

  const columnas = [
    { key: 'fechaHora', label: 'Fecha y Hora', render: (fechaHora) => formatearFechaHora(fechaHora), },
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
          : `ID: ${cita.medicoId}`
      }
    },
    { key: 'estado', label: 'Estado', render: (estado) => estado.charAt(0) + estado.slice(1).toLowerCase() },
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
          <Button icon={CalendarPlus} onClick={() => setMostrarFormulario(!mostrarFormulario)}>
            {mostrarFormulario ? 'Ocultar Formulario' : 'Nueva Cita'}
          </Button>
        )}
      </div>

      {errorGlobal && <p style={{ color: 'var(--color-error)' }}>{errorGlobal}</p>}
      {mostrarFormulario && !esMedico && <CitaForm onGuardar={handleGuardarCita} onCancelar={() => setMostrarFormulario(false)} />}
      
      {cargando ? <p>Cargando...</p> : <Table columns={columnas} data={citasFiltradas} emptyMessage="No hay citas" />}
    </>
  )
}

export default Citas