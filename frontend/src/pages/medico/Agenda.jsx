import { useState, useEffect } from 'react'
import Table from '../../components/Table'
import { getCitas } from '../../services/citaService'
import { listarPacientes } from '../../services/pacienteService'
import { CalendarCheck } from 'lucide-react'
import { formatearFechaHora } from '../../utils/formatoFecha'

function Agenda() {
  const [citas, setCitas] = useState([])
  const [pacientes, setPacientes] = useState([])
  const [cargando, setCargando] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    const cargarAgenda = async () => {
      setCargando(true)
      setError('')
      try {
        // El backend ya filtra por el JWT, no necesitamos enviar el medicoId
        const [datosCitas, datosPacientes] = await Promise.all([
          getCitas(),
          listarPacientes()
        ])

        setCitas(datosCitas)
        setPacientes(datosPacientes)
      } catch (err) {
        if (err.response?.status === 401 || err.response?.status === 403) {
          setError('No tienes autorización para ver tu agenda.')
        } else {
          setError('Error al cargar la agenda. Verifica la conexión con el servidor.')
        }
      } finally {
        setCargando(false)
      }
    }
    cargarAgenda()
  }, [])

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
      key: 'motivo',
      label: 'Motivo consulta',
      render: (motivo) => motivo || 'No especificado'
    },
    { 
      key: 'estado', 
      label: 'Estado',
      render: (estado) => estado.charAt(0) + estado.slice(1).toLowerCase()
    },
  ]

  return (
    <>
      {/* Punto 6: Título actualizado */}
      <h2 style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}> <CalendarCheck size={24} aria-hidden="true" />Mi agenda médica</h2>

      {error && <p style={{ color: 'var(--color-error)' }}>{error}</p>}

      {cargando ? (
        <p>Cargando agenda...</p>
      ) : (
        <Table
          columns={columnas}
          data={citas}
          emptyMessage="No tienes citas programadas"
        />
      )}

      <p style={{ marginTop: '1rem', color: 'var(--color-muted)', fontStyle: 'italic' }}>
        Esta vista es de solo lectura. Para modificar tu agenda, contacta a recepción.
      </p>
    </>
  )
}

export default Agenda