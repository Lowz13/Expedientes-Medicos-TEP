import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import ConsultaForm from '../../components/ConsultaForm'

function NuevaConsulta() {
  const navigate = useNavigate()
  const [pacienteSeleccionado] = useState({ id: 'P-001', nombre: 'Ana López' })
  const [mensajeExito, setMensajeExito] = useState('')

    const handleGuardarConsulta = () => {
    setMensajeExito('Consulta registrada correctamente.')
    setTimeout(() => setMensajeExito(''), 3000)
    return true 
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

      <ConsultaForm 
        pacienteId={pacienteSeleccionado.id}
        onGuardar={handleGuardarConsulta}
        onCancelar={handleCancelar} 
      />
    </>
  )
}

export default NuevaConsulta