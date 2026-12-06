import { useState, useEffect } from 'react'
import { useLocation } from 'react-router-dom'
import Table from '../../components/Table'
import { listarPacientes } from '../../services/pacienteService'
import { getConsultas } from '../../services/consultaService'
import { formatearFechaHora } from '../../utils/formatoFecha' 

function Historial() {
  const location = useLocation()
  const pacienteIdRecibido = location.state?.pacienteId || ''
  const mensajeExito = location.state?.mensajeExito || ''

  const [pacientes, setPacientes] = useState([])
  const [pacienteId, setPacienteId] = useState(pacienteIdRecibido)
  
  const [resultado, setResultado] = useState(null)
  const [cargando, setCargando] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    const cargarPacientes = async () => {
      try {
        const data = await listarPacientes()
        setPacientes(data)
      } catch {
        setError('Error al cargar la lista de pacientes.')
      }
    }
    cargarPacientes()
  }, [])

  useEffect(() => {
    if (!pacienteId) {
      return
    }

    let activo = true 

    const cargarHistorial = async () => {
      setCargando(true)
      setError('')
      try {
        const data = await getConsultas(pacienteId)
        if (activo) {
          setResultado({ pacienteId, data })
        }
      } catch (err) {
        if (activo) {
          if (err.response?.status === 401 || err.response?.status === 403) {
            setError('No tienes autorización para ver el historial clínico.')
          } else {
            setError('Error al cargar el historial. Revisa la conexión.')
          }
        }
      } finally {
        if (activo) setCargando(false)
      }
    }

    cargarHistorial()

    return () => { activo = false }
  }, [pacienteId])

  const columnas = [
    { 
      key: 'fechaConsulta', 
      label: 'Fecha y Hora', 
      render: (_, item) => formatearFechaHora(item.fechaConsulta) 
    },
    { 
      key: 'medicoId', 
      label: 'Médico',
      render: (_, item) => item.medicoNombre || `ID: ${item.medicoId}`
    },
    { key: 'diagnostico', label: 'Diagnóstico' },
    { key: 'tratamiento', label: 'Tratamiento' },
    { key: 'notasMedicas', label: 'Notas Médicas' },
  ]

  return (
    <>
      <div style={{ marginBottom: '1rem' }}>
        <h2>Historial clínico</h2>
      </div>

      {mensajeExito && (
       <div style={{
         padding: '1rem',
         backgroundColor: '#d4edda',
         color: '#155724',
         borderRadius: '4px',
         marginBottom: '1rem'
       }}>
         {mensajeExito}
       </div>
     )}

      <div style={{ marginBottom: '1.5rem', maxWidth: '400px' }}>
        <label htmlFor="pacienteHistorial" style={{ display: 'block', marginBottom: '0.5rem', fontWeight: 'bold' }}>
          Selecciona un Paciente:
        </label>
        <select
          id="pacienteHistorial"
          value={pacienteId}
          onChange={(e) => {
            setResultado(null)
            setError('')
            setPacienteId(e.target.value)
          }}
          style={{ width: '100%', padding: '0.5rem', borderRadius: '4px', border: '1px solid var(--color-border)' }}
        >
          <option value="">-- Selecciona un paciente --</option>
          {pacientes.map((p) => (
            <option key={p.id} value={p.id}>{p.nombre} {p.apellido || ''}</option>
          ))}
        </select>
      </div>

      {error && <p style={{ color: 'var(--color-error)' }}>{error}</p>}

      {!pacienteId ? (
        <p style={{ color: 'var(--color-muted)', fontStyle: 'italic' }}>
          Selecciona un paciente para cargar su historial clínico.
        </p>
      ) : error ? null : cargando || resultado?.pacienteId !== pacienteId ? (
        <p>Cargando historial...</p>
      ) : (
        <Table
          columns={columnas}
          data={resultado.data}
          emptyMessage="Este paciente no tiene consultas registradas."
        />
      )}
    </>
  )
}

export default Historial