import { useState, useEffect, useRef } from 'react'
import Input from './Input'
import Button from './Button'
import { CalendarPlus, X } from 'lucide-react'

function CitaForm({ pacientes, medicos, cargandoDatos, datosDisponibles, onGuardar, onCancelar }) {
  const [pacienteId, setPacienteId] = useState('')
  const [medicoId, setMedicoId] = useState('')
  const [fechaHora, setFechaHora] = useState('')
  const [motivo, setMotivo] = useState('')
  const [error, setError] = useState('')
  const [guardando, setGuardando] = useState(false)
  
  const enviandoRef = useRef(false)
  const montadoRef = useRef(false)
  const pacienteDisponible = pacientes.some((paciente) => paciente.id === pacienteId)
  const medicoDisponible = medicos.some((medico) => medico.id === medicoId)

  useEffect(() => {
    montadoRef.current = true
    return () => { montadoRef.current = false }
  }, [])

  const handleSubmit = async (e) => {
    e.preventDefault()
    
    if (cargandoDatos || !datosDisponibles || enviandoRef.current) return

    if (!pacienteDisponible || !medicoDisponible || !fechaHora) {
      setError('Todos los campos son obligatorios.')
      return
    }

    enviandoRef.current = true
    setGuardando(true)
    setError('')

    const respuesta = await onGuardar({ pacienteId, medicoId, fechaHora, motivo: motivo.trim() })
    
    if (!montadoRef.current) return

    if (!respuesta.exito) {
      setError(respuesta.mensaje)
    } else {
      setPacienteId('')
      setMedicoId('')
      setFechaHora('')
      setMotivo('')
    }
    
    enviandoRef.current = false
    setGuardando(false)
  }

  return (
    <div style={{ border: '1px solid var(--color-border)', padding: '1rem', marginBottom: '1rem', borderRadius: '8px', backgroundColor: 'var(--color-surface)' }}>
      <h3>Registrar Nueva Cita</h3>
      
      {cargandoDatos && <p>Cargando pacientes y médicos...</p>}
      {error && <p style={{ color: 'var(--color-error)', fontWeight: 'bold' }}>{error}</p>}

      <form onSubmit={handleSubmit} style={{ display: 'flex', gap: '1rem', flexWrap: 'wrap', alignItems: 'flex-end' }}>
        
        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem' }}>
          <label htmlFor="pacienteId" style={{ fontWeight: 'bold', fontSize: '0.9rem' }}>Paciente</label>
          <select 
            id="pacienteId" 
            value={pacienteDisponible ? pacienteId : ''}
            disabled={cargandoDatos || !datosDisponibles}
            onChange={(e) => setPacienteId(e.target.value)}
            style={{ padding: '0.5rem', borderRadius: '4px', border: '1px solid var(--color-border)' }}
          >
            <option value="">Selecciona un paciente</option>
            {pacientes.map(p => (
              <option key={p.id} value={p.id}>{p.nombre}</option>
            ))}
          </select>
        </div>

        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem' }}>
          <label htmlFor="medicoId" style={{ fontWeight: 'bold', fontSize: '0.9rem' }}>Médico</label>
          <select 
            id="medicoId" 
            value={medicoDisponible ? medicoId : ''}
            disabled={cargandoDatos || !datosDisponibles}
            onChange={(e) => setMedicoId(e.target.value)}
            style={{ padding: '0.5rem', borderRadius: '4px', border: '1px solid var(--color-border)' }}
          >
            <option value="">Selecciona un médico</option>
            {medicos.map(m => (
              <option key={m.id} value={m.id}>{m.nombre}</option>
            ))}
          </select>
        </div>

        <Input id="fechaHora" label="Fecha y Hora" type="datetime-local" value={fechaHora} onChange={(e) => setFechaHora(e.target.value)} />
        <Input id="motivo" label="Motivo de consulta" type="text" value={motivo} onChange={(e) => setMotivo(e.target.value)} placeholder="Ej. Consulta general"/>

        <div style={{ display: 'flex', gap: '0.5rem', marginBottom: '0.5rem' }}>
          <Button type="submit" icon={CalendarPlus} disabled={guardando || cargandoDatos || !datosDisponibles}>
            {guardando ? 'Guardando...' : 'Guardar'}
          </Button>
          <Button variant="secondary" icon={X} onClick={onCancelar} disabled={guardando}>
            Cerrar
          </Button>
        </div>

      </form>
    </div>
  )
}

export default CitaForm