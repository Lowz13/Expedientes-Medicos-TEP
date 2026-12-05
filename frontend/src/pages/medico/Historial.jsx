import { useState, useEffect } from 'react'
import Table from '../../components/Table'
import { getConsultas } from '../../services/consultaService'

function Historial() {
  const [historial, setHistorial] = useState([])
  const [cargando, setCargando] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    const cargarHistorial = async () => {
      setCargando(true)
      setError('')
      try {
        const data = await getConsultas()
        setHistorial(data)
      } catch (err) {
        // Verificamos si es un error de autorización (401/403)
        if (err.response?.status === 401 || err.response?.status === 403) {
          setError('No tienes autorización para ver el historial clínico.')
        } else {
          setError('Error al cargar el historial. Revisa la conexión con el servidor.')
        }
      } finally {
        setCargando(false)
      }
    }
    cargarHistorial()
  }, [])

  const columnas = [
    { key: 'fecha', label: 'Fecha' },
    { key: 'medico', label: 'Médico', render: (_, item) => item.medico?.nombre || item.medicoId },
    { key: 'motivo', label: 'Motivo de consulta' },
    { key: 'diagnostico', label: 'Diagnóstico' },
    { key: 'tratamiento', label: 'Tratamiento' },
  ]

  return (
    <>
      <div style={{ marginBottom: '1rem' }}>
        <h2>Historial clínico del paciente</h2>
      </div>

      {error && <p style={{ color: 'var(--color-error)' }}>{error}</p>}

      {cargando ? (
        <p>Cargando historial...</p>
      ) : (
        <Table
          columns={columnas}
          data={historial}
          emptyMessage="Este paciente no tiene consultas registradas."
        />
      )}
    </>
  )
}

export default Historial