import { useState, useEffect, useRef } from 'react'
import { useLocation } from 'react-router-dom'
import Table from '../../components/Table'
import { listarPacientes } from '../../services/pacienteService'
import { getConsultas, descargarReportePdf } from '../../services/consultaService'
import { subirArchivo, obtenerArchivo } from '../../services/archivoService'
import { formatearFechaHora } from '../../utils/formatoFecha' 

function Historial() {
  const location = useLocation()
  const pacienteIdRecibido = location.state?.pacienteId || ''

  const [pacientes, setPacientes] = useState([])
  const [pacienteId, setPacienteId] = useState(pacienteIdRecibido)
  
  const [historial, setHistorial] = useState([])
  const [cargando, setCargando] = useState(false)
  const [error, setError] = useState('')
  
  const [mensajeExito, setMensajeExito] = useState('')
  const [errorArchivo, setErrorArchivo] = useState('')
  const fileInputRef = useRef(null)
  const [consultaSeleccionada, setConsultaSeleccionada] = useState(null)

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
    if (!pacienteId) return

    let activo = true 

    const cargarHistorial = async () => {
      setCargando(true)
      setError('')
      try {
        const data = await getConsultas(pacienteId)
        if (activo) setHistorial(data)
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

  const historialAMostrar = pacienteId ? historial : []

  // --- Lógica de archivos (FB-07) ---
  const handleSubirClick = (consulta) => {
    setConsultaSeleccionada(consulta)
    setErrorArchivo('')
    setMensajeExito('')
    fileInputRef.current.click()
  }

  const handleFileChange = async (event) => {
    const file = event.target.files[0]
    if (!file || !consultaSeleccionada) return

    try {
      await subirArchivo(file, consultaSeleccionada.id, pacienteId)
      setMensajeExito('Archivo subido correctamente.')
      setTimeout(() => setMensajeExito(''), 3000)
    } catch (err) {
      setErrorArchivo(err.message || 'Error al subir el archivo.')
    } finally {
      event.target.value = null
    }
  }

  const handleDescargar = async (archivoId) => {
    try {
      const blob = await obtenerArchivo(archivoId)
      const url = window.URL.createObjectURL(blob)
      const a = document.createElement('a')
      a.href = url
      a.download = `archivo_clinico_${archivoId}`
      document.body.appendChild(a)
      a.click()
      a.remove()
      window.URL.revokeObjectURL(url)
    } catch {
      setErrorArchivo('Error al descargar el archivo.')
    }
  }

  // --- NUEVO (FB-08): Descargar PDF ---
  const handleDescargarPdf = async (consultaId) => {
    try {
      setError('')
      const blob = await descargarReportePdf(consultaId)
      const url = window.URL.createObjectURL(blob)
      const a = document.createElement('a')
      a.href = url
      // Nombre del archivo PDF
      a.download = `Reporte_Consulta_${consultaId}.pdf`
      document.body.appendChild(a)
      a.click()
      a.remove()
      window.URL.revokeObjectURL(url)
    } catch {
      setError('Error al descargar el reporte PDF.')
    }
  }

  const columnas = [
    { 
      key: 'fechaConsulta', 
      label: 'Fecha y Hora', 
      render: (_, item) => formatearFechaHora(item.fechaConsulta) 
    },
    { 
      key: 'medicoId', 
      label: 'Médico',
      render: (_, item) => item.medico?.nombre || `ID: ${item.medicoId}` 
    },
    { key: 'diagnostico', label: 'Diagnóstico' },
    { key: 'tratamiento', label: 'Tratamiento' },
    { key: 'notasMedicas', label: 'Notas Médicas' },
    {
      key: 'acciones',
      label: 'Acciones',
      render: (_, consulta) => (
        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.5rem' }}>
          {/* Botón PDF (FB-08) */}
          <button 
            onClick={() => handleDescargarPdf(consulta.id)} 
            style={{ cursor: 'pointer', padding: '0.3rem 0.5rem', backgroundColor: 'var(--color-primary)', color: 'white', border: 'none', borderRadius: '4px' }}
          >
            📄 Descargar PDF
          </button>
          
          {/* Botones de archivos (FB-07) */}
          <div style={{ display: 'flex', gap: '0.5rem' }}>
            <button onClick={() => handleSubirClick(consulta)} style={{ cursor: 'pointer', fontSize: '0.8rem' }}>
              Subir
            </button>
            {consulta.archivoId && (
              <button onClick={() => handleDescargar(consulta.archivoId)} style={{ cursor: 'pointer', fontSize: '0.8rem' }}>
                Descargar
              </button>
            )}
          </div>
        </div>
      ),
    },
  ]

  return (
    <>
      <div style={{ marginBottom: '1rem' }}>
        <h2>Historial clínico</h2>
      </div>

      <input 
        type="file" 
        ref={fileInputRef} 
        onChange={handleFileChange} 
        accept="image/jpeg, image/png, application/pdf" 
        style={{ display: 'none' }} 
      />

      {mensajeExito && (
        <div style={{ padding: '0.5rem', backgroundColor: '#d4edda', color: '#155724', borderRadius: '4px', marginBottom: '1rem' }}>
          {mensajeExito}
        </div>
      )}
      {errorArchivo && (
        <div style={{ padding: '0.5rem', backgroundColor: '#f8d7da', color: '#721c24', borderRadius: '4px', marginBottom: '1rem' }}>
          {errorArchivo}
        </div>
      )}

      <div style={{ marginBottom: '1.5rem', maxWidth: '400px' }}>
        <label htmlFor="pacienteHistorial" style={{ display: 'block', marginBottom: '0.5rem', fontWeight: 'bold' }}>
          Selecciona un Paciente:
        </label>
        <select
          id="pacienteHistorial"
          value={pacienteId}
          onChange={(e) => setPacienteId(e.target.value)}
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
      ) : cargando ? (
        <p>Cargando historial...</p>
      ) : (
        <Table
          columns={columnas}
          data={historialAMostrar}
          emptyMessage="Este paciente no tiene consultas registradas."
        />
      )}
    </>
  )
}

export default Historial