import { useState, useEffect } from 'react'
import { useNavigate } from 'react-router-dom'
import ConsultaForm from '../../components/ConsultaForm'
import { listarPacientes } from '../../services/pacienteService'
import { crearConsulta } from '../../services/consultaService'

function NuevaConsulta() {
  const navigate = useNavigate()
  
  const [pacientes, setPacientes] = useState([])
  const [pacienteId, setPacienteId] = useState('')
  const [cargandoPacientes, setCargandoPacientes] = useState(true)
  const [errorPacientes, setErrorPacientes] = useState('')

  const [mensajeExito, setMensajeExito] = useState('')
  const [errorGlobal, setErrorGlobal] = useState('')

  useEffect(() => {
    const cargarPacientes = async () => {
      try {
        const data = await listarPacientes()
        setPacientes(data)
      } catch (err) {
        setErrorPacientes('Error al cargar la lista de pacientes.')
      } finally {
        setCargandoPacientes(false)
      }
    }
    cargarPacientes()
  }, [])

  const handleGuardarConsulta = async (datosConsulta) => {
    try {
      const sesion = JSON.parse(sessionStorage.getItem('medisync_sesion') || '{}')
      const medicoId = sesion.medicoId || sesion.usuarioId 

      const payload = {
        pacienteId: pacienteId,
        medicoId: medicoId,
        citaId: null, 
        fechaConsulta: new Date().toISOString().slice(0, 19), 
        diagnostico: datosConsulta.diagnostico,
        tratamiento: datosConsulta.tratamiento,
        notasMedicas: datosConsulta.notasMedicas
      }

      await crearConsulta(payload)
      
      setMensajeExito('Consulta registrada correctamente. Redirigiendo al historial...')
      
      setTimeout(() => {
        navigate('/historial', { state: { pacienteId } })
      }, 1500)
      
      return true 
    } catch (err) {
      if (err.response?.status === 401 || err.response?.status === 403) {
        setErrorGlobal('No tienes permiso para registrar consultas.')
      } else {
        setErrorGlobal('Error al guardar la consulta. Revisa tu conexión.')
      }
      return false
    }
  }

  const handleCancelar = () => {
    navigate('/agenda')
  }

  return (
    <>
      <div style={{ marginBottom: '1rem' }}>
        <h2>Nueva Consulta Médica</h2>
      </div>

      {mensajeExito && (
        <div style={{ padding: '1rem', backgroundColor: '#d4edda', color: '#155724', borderRadius: '4px', marginBottom: '1rem' }}>
          {mensajeExito}
        </div>
      )}
      
      {errorGlobal && (
        <div style={{ padding: '1rem', backgroundColor: '#f8d7da', color: '#721c24', borderRadius: '4px', marginBottom: '1rem' }}>
          {errorGlobal}
        </div>
      )}

      {cargandoPacientes ? (
        <p>Cargando pacientes...</p>
      ) : errorPacientes ? (
        <p style={{ color: 'var(--color-error)' }}>{errorPacientes}</p>
      ) : (
        <div style={{ marginBottom: '1.5rem', maxWidth: '400px' }}>
          <label htmlFor="pacienteSelect" style={{ display: 'block', marginBottom: '0.5rem', fontWeight: 'bold' }}>
            Selecciona al Paciente:
          </label>
          <select
            id="pacienteSelect"
            value={pacienteId}
            onChange={(e) => setPacienteId(e.target.value)}
            style={{ width: '100%', padding: '0.5rem', borderRadius: '4px', border: '1px solid var(--color-border)' }}
          >
            <option value="">-- Elige un paciente --</option>
            {pacientes.map((p) => (
              <option key={p.id} value={p.id}>{p.nombre} {p.apellido || ''}</option>
            ))}
          </select>
        </div>
      )}

      {pacienteId ? (
        <ConsultaForm 
          pacienteId={pacienteId}
          onGuardar={handleGuardarConsulta}
          onCancelar={handleCancelar} 
        />
      ) : (
        <p style={{ color: 'var(--color-muted)', fontStyle: 'italic' }}>
          Selecciona un paciente para habilitar el formulario de consulta.
        </p>
      )}
    </>
  )
}

export default NuevaConsulta