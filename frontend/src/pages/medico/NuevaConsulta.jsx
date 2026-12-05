import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import ConsultaForm from '../../components/ConsultaForm'
import { crearConsulta } from '../../services/consultaService'

function NuevaConsulta() {
  const navigate = useNavigate()
  // Idealmente este ID debería venir por URL o un selector
  const [pacienteSeleccionado] = useState({ id: 'P-001', nombre: 'Ana López' })
  const [mensajeExito, setMensajeExito] = useState('')
  const [errorGlobal, setErrorGlobal] = useState('')

  const handleGuardarConsulta = async (datosConsulta) => {
    try {
      await crearConsulta({
        ...datosConsulta,
        pacienteId: pacienteSeleccionado.id
      })
      
      setMensajeExito('Consulta registrada correctamente. Redirigiendo al historial...')
      
      // Esperamos 2 segundos y redirigimos al historial para que vea la nueva consulta
      setTimeout(() => {
        navigate('/historial')
      }, 2000)
      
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
        <p style={{ color: 'var(--color-muted)' }}>
          Paciente: <strong>{pacienteSeleccionado.nombre}</strong> (ID: {pacienteSeleccionado.id})
        </p>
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

      <ConsultaForm 
        pacienteId={pacienteSeleccionado.id}
        onGuardar={handleGuardarConsulta}
        onCancelar={handleCancelar} 
      />
    </>
  )
}

export default NuevaConsulta