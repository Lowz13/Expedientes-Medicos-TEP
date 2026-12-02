import { useState } from 'react'
import Input from './Input'
import Button from './Button'

function CitaForm({ onGuardar, onCancelar }) {
  const [pacienteId, setPacienteId] = useState('')
  const [medicoId, setMedicoId] = useState('')
  const [fechaHora, setFechaHora] = useState('')
  const [error, setError] = useState('')
  const [guardando, setGuardando] = useState(false) // Nuevo estado

  const handleSubmit = async (e) => {
    e.preventDefault()
    
    if (!pacienteId.trim() || !medicoId.trim() || !fechaHora) {
      setError('Todos los campos son obligatorios.')
      return
    }

    setGuardando(true)
    setError('')

    // Esperamos a que el padre confirme si se guardó (Punto 3)
    const exito = await onGuardar({ pacienteId, medicoId, fechaHora })
    
    if (!exito) {
      setError('Conflicto de horario o error al guardar la cita.')
    } else {
      setPacienteId('')
      setMedicoId('')
      setFechaHora('')
    }
    
    setGuardando(false)
  }

  return (
    <div style={{ border: '1px solid var(--color-border)', padding: '1rem', marginBottom: '1rem', borderRadius: '8px', backgroundColor: 'var(--color-surface)' }}>
      <h3>Registrar Nueva Cita</h3>
      
      {error && <p style={{ color: 'var(--color-error)', fontWeight: 'bold' }}>{error}</p>}

      <form onSubmit={handleSubmit} style={{ display: 'flex', gap: '1rem', flexWrap: 'wrap', alignItems: 'flex-end' }}>
        
        <Input id="pacienteId" label="ID Paciente" type="text" value={pacienteId} onChange={(e) => setPacienteId(e.target.value)} placeholder="Ej. P-001" />
        <Input id="medicoId" label="ID Médico" type="text" value={medicoId} onChange={(e) => setMedicoId(e.target.value)} placeholder="Ej. M-001" />
        <Input id="fechaHora" label="Fecha y Hora" type="datetime-local" value={fechaHora} onChange={(e) => setFechaHora(e.target.value)} />

        <div style={{ display: 'flex', gap: '0.5rem', marginBottom: '0.5rem' }}>
          <Button type="submit" disabled={guardando}>
            {guardando ? 'Guardando...' : 'Guardar'}
          </Button>
          <Button variant="secondary" onClick={onCancelar} disabled={guardando}>
            Cerrar
          </Button>
        </div>

      </form>
    </div>
  )
}

export default CitaForm