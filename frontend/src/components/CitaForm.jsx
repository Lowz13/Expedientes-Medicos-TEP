import { useState, useRef } from 'react'
import Input from './Input'
import Button from './Button'

// Punto 4: Datos de prueba para los selects (puedes conectarlos a la API después)
const pacientesMock = [
  { id: 'P-001', nombre: 'Ana López' },
  { id: 'P-002', nombre: 'Carlos Pérez' },
  { id: 'P-003', nombre: 'María Solís' }
]

const medicosMock = [
  { id: 'M-001', nombre: 'Dr. Martínez' },
  { id: 'M-002', nombre: 'Dra. García' }
]

function CitaForm({ onGuardar, onCancelar }) {
  const [pacienteId, setPacienteId] = useState('')
  const [medicoId, setMedicoId] = useState('')
  const [fechaHora, setFechaHora] = useState('')
  const [error, setError] = useState('')
  const [guardando, setGuardando] = useState(false)
  
  // Punto 8: Referencia para evitar envíos duplicados
  const enviandoRef = useRef(false)

  const handleSubmit = async (e) => {
    e.preventDefault()
    
    if (!pacienteId || !medicoId || !fechaHora) {
      setError('Todos los campos son obligatorios.')
      return
    }

    // Punto 8: Bloqueo de doble clic
    if (enviandoRef.current) return

    enviandoRef.current = true
    setGuardando(true)
    setError('')

    const respuesta = await onGuardar({ pacienteId, medicoId, fechaHora })
    
    if (!respuesta.exito) {
      setError(respuesta.mensaje)
    } else {
      setPacienteId('')
      setMedicoId('')
      setFechaHora('')
    }
    
    enviandoRef.current = false
    setGuardando(false)
  }

  return (
    <div style={{ border: '1px solid var(--color-border)', padding: '1rem', marginBottom: '1rem', borderRadius: '8px', backgroundColor: 'var(--color-surface)' }}>
      <h3>Registrar Nueva Cita</h3>
      
      {error && <p style={{ color: 'var(--color-error)', fontWeight: 'bold' }}>{error}</p>}

      <form onSubmit={handleSubmit} style={{ display: 'flex', gap: '1rem', flexWrap: 'wrap', alignItems: 'flex-end' }}>
        
        {/* Punto 4: Select para Paciente */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem' }}>
          <label htmlFor="pacienteId" style={{ fontWeight: 'bold', fontSize: '0.9rem' }}>Paciente</label>
          <select 
            id="pacienteId" 
            value={pacienteId} 
            onChange={(e) => setPacienteId(e.target.value)}
            style={{ padding: '0.5rem', borderRadius: '4px', border: '1px solid var(--color-border)' }}
          >
            <option value="">Selecciona un paciente</option>
            {pacientesMock.map(p => (
              <option key={p.id} value={p.id}>{p.nombre}</option>
            ))}
          </select>
        </div>

        {/* Punto 4: Select para Médico */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem' }}>
          <label htmlFor="medicoId" style={{ fontWeight: 'bold', fontSize: '0.9rem' }}>Médico</label>
          <select 
            id="medicoId" 
            value={medicoId} 
            onChange={(e) => setMedicoId(e.target.value)}
            style={{ padding: '0.5rem', borderRadius: '4px', border: '1px solid var(--color-border)' }}
          >
            <option value="">Selecciona un médico</option>
            {medicosMock.map(m => (
              <option key={m.id} value={m.id}>{m.nombre}</option>
            ))}
          </select>
        </div>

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