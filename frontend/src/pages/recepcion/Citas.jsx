import { useState, useEffect } from 'react'
import Table from '../../components/Table'
import CitaForm from '../../components/CitaForm'
import Input from '../../components/Input'
import Button from '../../components/Button'
import { getCitas, crearCita, cancelarCita } from '../../services/citaService'

function Citas() {
  const [citas, setCitas] = useState([])
  const [cargando, setCargando] = useState(true)
  const [errorGlobal, setErrorGlobal] = useState('')
  const [fecha, setFecha] = useState('')
  const [medico, setMedico] = useState('')
  const [mostrarFormulario, setMostrarFormulario] = useState(false)

  // Punto 5: Detectamos el rol
  const sesion = JSON.parse(sessionStorage.getItem('medisync_sesion') || '{}')
  const esMedico = sesion.rol === 'MEDICO'

  const cargarCitas = async () => {
    setCargando(true)
    try {
      const data = await getCitas()
      setCitas(data)
    } catch (err) {
      setErrorGlobal('Error al cargar las citas.')
    } finally {
      setCargando(false)
    }
  }

  useEffect(() => {
    cargarCitas()
  }, [])

  const citasFiltradas = citas.filter((cita) => {
    const cumpleFecha = !fecha || cita.fechaHora.startsWith(fecha)
    const nombreMedico = cita.medico?.nombre || cita.medicoId || ''
    const cumpleMedico = !medico || nombreMedico.toLowerCase().includes(medico.toLowerCase())
    return cumpleFecha && cumpleMedico
  })

  const handleGuardarCita = async (nuevaCita) => {
    try {
      await crearCita(nuevaCita)
      await cargarCitas()
      setMostrarFormulario(false)
      return true
    } catch (err) {
      if (err.response?.status === 409) {
        alert(err.response?.data?.message || 'Conflicto de horario.')
        return false
      }
      alert('Error al registrar.')
      return false
    }
  }

  const handleCancelarCita = async (id) => {
    if (!window.confirm('¿Cancelar esta cita?')) return
    try {
      await cancelarCita(id)
      await cargarCitas()
    } catch (err) {
      alert('Error al cancelar.')
    }
  }

  const columnas = [
    { key: 'fechaHora', label: 'Fecha y Hora' },
    { key: 'paciente', label: 'Paciente', render: (_, cita) => cita.paciente?.nombre || cita.pacienteId },
    { key: 'medico', label: 'Médico', render: (_, cita) => cita.medico?.nombre || cita.medicoId },
    { key: 'estado', label: 'Estado', render: (estado) => estado.charAt(0) + estado.slice(1).toLowerCase() },
    {
      key: 'acciones',
      label: 'Acciones',
      // Punto 5: Solo mostramos acciones si NO es médico
      render: (_, cita) => esMedico ? null : (
        <div style={{ display: 'flex', gap: '0.5rem' }}>
          {cita.estado === 'PROGRAMADA' && (
            <Button variant="secondary" onClick={() => handleCancelarCita(cita.id)}>
              Cancelar
            </Button>
          )}
        </div>
      ),
    },
  ]

  return (
    <>
      <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: '1rem' }}>
        <div style={{ display: 'flex', gap: '1rem' }}>
          <Input id="filtroFecha" label="Filtrar por fecha" type="date" value={fecha} onChange={(e) => setFecha(e.target.value)} />
          <Input id="filtroMedico" label="Filtrar por médico" type="text" value={medico} onChange={(e) => setMedico(e.target.value)} />
        </div>
        {/* Solo mostramos el botón de Nueva Cita si NO es médico */}
        {!esMedico && (
          <Button onClick={() => setMostrarFormulario(!mostrarFormulario)}>
            {mostrarFormulario ? 'Ocultar Formulario' : '+ Nueva Cita'}
          </Button>
        )}
      </div>

      {errorGlobal && <p style={{ color: 'var(--color-error)' }}>{errorGlobal}</p>}
      {mostrarFormulario && !esMedico && <CitaForm onGuardar={handleGuardarCita} onCancelar={() => setMostrarFormulario(false)} />}
      
      {cargando ? <p>Cargando...</p> : <Table columns={columnas} data={citasFiltradas} emptyMessage="No hay citas" />}
    </>
  )
}

export default Citas