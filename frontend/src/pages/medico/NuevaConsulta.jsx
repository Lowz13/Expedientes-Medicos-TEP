import { useState, useEffect } from 'react'
import { useNavigate } from 'react-router-dom'
import ConsultaForm from '../../components/ConsultaForm'
import FichaClinicaPaciente from '../../components/FichaClinicaPaciente'
import { listarPacientes } from '../../services/pacienteService'
import { crearConsulta } from '../../services/consultaService'

function NuevaConsulta() {
  const navigate = useNavigate()
  
  const [pacientes, setPacientes] = useState([])
  const [pacienteId, setPacienteId] = useState('')
  const [cargandoPacientes, setCargandoPacientes] = useState(true)
  const [errorPacientes, setErrorPacientes] = useState('')

  const [errorGlobal, setErrorGlobal] = useState('')
  const pacienteSeleccionado = pacientes.find((paciente) => paciente.id === pacienteId)

  useEffect(() => {
    const cargarPacientes = async () => {
      try {
        const data = await listarPacientes()
        setPacientes(data)
      } catch {
        setErrorPacientes('Error al cargar la lista de pacientes.')
      } finally {
        setCargandoPacientes(false)
      }
    }
    cargarPacientes()
  }, [])

  const handleGuardarConsulta = async (datosConsulta) => {
    setErrorGlobal('')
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
      
      navigate('/historial', {
        state: {
          pacienteId,
          mensajeExito: 'Consulta registrada correctamente.'
        },
        replace: true
      })
      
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
              <option key={p.id} value={p.id}>
                {[p.nombre, p.apellidoPaterno, p.apellidoMaterno].filter(Boolean).join(' ')}
              </option>
            ))}
          </select>
        </div>
      )}

      {pacienteSeleccionado ? (
        <>
          <FichaClinicaPaciente key={pacienteSeleccionado.id} paciente={pacienteSeleccionado} />
          <ConsultaForm
            pacienteId={pacienteId}
            onGuardar={handleGuardarConsulta}
            onCancelar={handleCancelar}
          />
        </>
      ) : (
        <p style={{ color: 'var(--color-muted)', fontStyle: 'italic' }}>
          Selecciona un paciente para habilitar el formulario de consulta.
        </p>
      )}
    </>
  )
}

export default NuevaConsulta