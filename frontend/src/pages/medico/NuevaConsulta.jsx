import { useState } from 'react'
import ConsultaForm from '../../components/ConsultaForm'

function NuevaConsulta() {
  // Simulamos que ya hay un paciente seleccionado (En la vida real, vendría de la ruta o de un selector)
  const [pacienteSeleccionado] = useState({ id: 'P-001', nombre: 'Ana López' })
  const [mensajeExito, setMensajeExito] = useState('')

  const handleGuardarConsulta = (datosConsulta) => {
    console.log('Datos de la consulta a enviar al backend:', datosConsulta)
    
    // Simulamos una respuesta exitosa
    setMensajeExito('Consulta registrada correctamente.')
    
    // Ocultamos el mensaje después de 3 segundos
    setTimeout(() => setMensajeExito(''), 3000)
    
    return true // Le avisamos al formulario que todo salió bien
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
        onCancelar={() => setMensajeExito('')} 
      />
    </>
  )
}

export default NuevaConsulta