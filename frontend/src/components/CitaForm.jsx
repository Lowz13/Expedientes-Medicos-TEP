import { useState, useEffect, useRef } from 'react'
import axios from 'axios'
import Input from './Input'
import Button from './Button'
import { CalendarPlus, X } from 'lucide-react'

function CitaForm({ onGuardar, onCancelar }) {
  const [pacienteId, setPacienteId] = useState('')
  const [medicoId, setMedicoId] = useState('')
  const [fechaHora, setFechaHora] = useState('')
  const [motivo, setMotivo] = useState('')
  const [error, setError] = useState('')
  const [guardando, setGuardando] = useState(false)
  
  const [pacientes, setPacientes] = useState([])
  const [medicos, setMedicos] = useState([])
  const [cargandoDatos, setCargandoDatos] = useState(true)

  const enviandoRef = useRef(false)

  // Punto: Obtener pacientes y médicos reales
  useEffect(() => {
    const cargarDatos = async () => {
      setCargandoDatos(true)
      try {
        const token = JSON.parse(sessionStorage.getItem('medisync_sesion'))?.token
        
        // Ajusta estas URLs si tus endpoints son diferentes
        const [resPacientes, resMedicos] = await Promise.all([
          axios.get('http://localhost:8080/api/pacientes', { headers: { Authorization: `Bearer ${token}` } }),
          axios.get('http://localhost:8080/api/medicos', { headers: { Authorization: `Bearer ${token}` } })
        ])
        
        setPacientes(resPacientes.data)
        setMedicos(resMedicos.data)
      } catch  {
        setError('Error al cargar la lista de pacientes o médicos.')
      } finally {
        setCargandoDatos(false)
      }
    }
    cargarDatos()
  }, [])

  const handleSubmit = async (e) => {
    e.preventDefault()
    
    if (!pacienteId || !medicoId || !fechaHora) {
      setError('Todos los campos son obligatorios.')
      return
    }

    if (enviandoRef.current) return

    enviandoRef.current = true
    setGuardando(true)
    setError('')

    const respuesta = await onGuardar({ pacienteId, medicoId, fechaHora, motivo: motivo.trim() })
    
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

  if (cargandoDatos) return <p>Cargando pacientes y médicos...</p>

  return (
    <div style={{ border: '1px solid var(--color-border)', padding: '1rem', marginBottom: '1rem', borderRadius: '8px', backgroundColor: 'var(--color-surface)' }}>
      <h3>Registrar Nueva Cita</h3>
      
      {error && <p style={{ color: 'var(--color-error)', fontWeight: 'bold' }}>{error}</p>}

      <form onSubmit={handleSubmit} style={{ display: 'flex', gap: '1rem', flexWrap: 'wrap', alignItems: 'flex-end' }}>
        
        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem' }}>
          <label htmlFor="pacienteId" style={{ fontWeight: 'bold', fontSize: '0.9rem' }}>Paciente</label>
          <select 
            id="pacienteId" 
            value={pacienteId} 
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
            value={medicoId} 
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
          <Button type="submit" icon={CalendarPlus} disabled={guardando}>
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