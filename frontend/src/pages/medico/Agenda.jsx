import { useState, useEffect } from 'react'
import Table from '../../components/Table'
import { getCitas } from '../../services/citaService'

function Agenda() {
  const [citas, setCitas] = useState([])
  const [cargando, setCargando] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    const cargarAgenda = async () => {
      setCargando(true)
      setError('')
      try {
        // El backend ya filtra por el JWT, no necesitamos enviar el medicoId
        const data = await getCitas()
        setCitas(data)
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
    { key: 'fechaHora', label: 'Fecha y Hora' },
    { 
      key: 'paciente', 
      label: 'Paciente',
      // Fallback para mostrar un texto claro si no viene el nombre
      render: (_, cita) => cita.paciente?.nombre || `ID: ${cita.pacienteId}` 
    },
    { key: 'motivo', label: 'Motivo consulta' },
    { 
      key: 'estado', 
      label: 'Estado',
      render: (estado) => estado.charAt(0) + estado.slice(1).toLowerCase()
    },
  ]

  return (
    <>
      {/* Punto 6: Título actualizado */}
      <h2>Mi agenda médica</h2>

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