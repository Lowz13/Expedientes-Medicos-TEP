import { useEffect, useRef, useState } from 'react'
import Input from './Input'
import Button from './Button'
import { SaveCheck, X } from 'lucide-react'

function ConsultaForm({ pacienteId, onGuardar, onCancelar }) {
  const [diagnostico, setDiagnostico] = useState('')
  const [tratamiento, setTratamiento] = useState('')
  const [observaciones, setObservaciones] = useState('')
  const [error, setError] = useState('')
  const [guardando, setGuardando] = useState(false)
  const enviando = useRef(false)
  const montado = useRef(false)

  useEffect(() => {
    montado.current = true
    return () => { montado.current = false }
  }, [])

  const handleSubmit = async (e) => {
    e.preventDefault()
    
    if (enviando.current) return

    if (!pacienteId) {
      setError('Debes seleccionar un paciente primero.')
      return
    }

    if (!diagnostico.trim() || !tratamiento.trim()) {
      setError('El diagnóstico y el tratamiento son obligatorios.')
      return
    }

    enviando.current = true
    setGuardando(true)
    setError('')

    try {
      const mensaje = await onGuardar({
        pacienteId,
        diagnostico: diagnostico.trim(),
        tratamiento: tratamiento.trim(),
        notasMedicas: observaciones.trim(),
      })
      if (montado.current && mensaje) setError(mensaje)
    } catch {
      if (montado.current) setError('Ocurrió un error al guardar la consulta.')
    } finally {
      enviando.current = false
      if (montado.current) setGuardando(false)
    }
  }

  const handleCancelarClick = () => {
    setDiagnostico('')
    setTratamiento('')
    setObservaciones('')
    setError('')
    if (onCancelar) onCancelar() 
  }

  return (
    <div style={{ border: '1px solid var(--color-border)', padding: '1.5rem', borderRadius: '8px', backgroundColor: 'var(--color-surface)', maxWidth: '600px' }}>
      <h3>Registrar Nueva Consulta</h3>
      
      {error && <p role="alert" style={{ color: 'var(--color-error)', fontWeight: 'bold' }}>{error}</p>}

      <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
        
        <Input 
          id="diagnostico"
          label="Diagnóstico *"
          type="text" 
          disabled={guardando}
          value={diagnostico} 
          onChange={(e) => setDiagnostico(e.target.value)} 
          placeholder="Ej. Faringitis aguda"
        />

        <Input 
          id="tratamiento"
          label="Tratamiento *"
          type="text" 
          disabled={guardando}
          value={tratamiento} 
          onChange={(e) => setTratamiento(e.target.value)} 
          placeholder="Ej. Antibióticos por 7 días"
        />

        <div>
          <label htmlFor="observaciones" style={{ display: 'block', marginBottom: '0.5rem', fontWeight: 'bold' }}>
            Notas Médicas / Observaciones
          </label>
          <textarea
            id="observaciones"
            disabled={guardando}
            value={observaciones}
            onChange={(e) => setObservaciones(e.target.value)}
            rows="3"
            placeholder="Notas adicionales (opcional)"
            style={{ width: '100%', padding: '0.5rem', borderRadius: '4px', border: '1px solid var(--color-border)', fontFamily: 'inherit' }}
          />
        </div>

        <div style={{ display: 'flex', gap: '0.5rem', marginTop: '1rem' }}>
          <Button type="submit" icon={SaveCheck} disabled={guardando}>
            {guardando ? 'Guardando...' : 'Guardar Consulta'}
          </Button>
          <Button type="button" icon={X} variant="secondary" onClick={handleCancelarClick} disabled={guardando}>
            Cancelar
          </Button>
        </div>

      </form>
    </div>
  )
}

export default ConsultaForm