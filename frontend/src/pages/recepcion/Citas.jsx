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

  const cargarCitas = async () => {
    setCargando(true)
    setErrorGlobal('')
    try {
      const data = await getCitas()
      setCitas(data)
    } catch (err) {
      if (err.response?.status === 401 || err.response?.status === 403) {
        setErrorGlobal('No tienes autorización para ver las citas.')
      } else {
        setErrorGlobal('Error al cargar las citas. ¿El backend está encendido?')
      }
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
        alert(err.response?.data?.message || 'Conflicto: El médico ya tiene una cita en ese horario.')
        return false
      }
      if (err.response?.status === 401 || err.response?.status === 403) {
        alert('No tienes permiso para registrar citas.')
      } else {
        alert('Error al registrar la cita. Revisa los datos.')
      }
      return false
    }
  }

  const handleCancelarCita = async (id) => {
    if (!window.confirm('¿Estás seguro de que deseas cancelar esta cita?')) return

    try {
      await cancelarCita(id)
      await cargarCitas()
    } catch (err) {
      if (err.response?.status === 401 || err.response?.status === 403) {
        alert('No tienes permiso para cancelar esta cita.')
      } else {
        alert('Error al cancelar la cita.')
      }
    }
  }

  const columnas = [
    { key: 'fechaHora', label: 'Fecha y Hora' },
    { 
      key: 'paciente', 
      label: 'Paciente',
      render: (_, cita) => cita.paciente?.nombre || cita.pacienteId
    },
    { 
      key: 'medico', 
      label: 'Médico',
      render: (_, cita) => cita.medico?.nombre || cita.medicoId
    },
    { 
      key: 'estado', 
      label: 'Estado',
      render: (estado) => estado.charAt(0) + estado.slice(1).toLowerCase()
    },
    {
      key: 'acciones',
      label: 'Acciones',
      render: (_, cita) => (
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
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1rem', flexWrap: 'wrap', gap: '1rem' }}>
        <div style={{ display: 'flex', gap: '1rem', flexWrap: 'wrap', alignItems: 'flex-end' }}>
          <Input
            id="filtroFecha"
            label="Filtrar por fecha"
            type="date"
            value={fecha}
            onChange={(e) => setFecha(e.target.value)}
          />
          <Input
            id="filtroMedico"
            label="Filtrar por médico"
            type="text"
            placeholder="Nombre del médico"
            value={medico}
            onChange={(e) => setMedico(e.target.value)}
          />
        </div>
        <Button onClick={() => setMostrarFormulario(!mostrarFormulario)}>
          {mostrarFormulario ? 'Ocultar Formulario' : '+ Nueva Cita'}
        </Button>
      </div>

      {errorGlobal && <p style={{ color: 'var(--color-error)', fontWeight: 'bold' }}>{errorGlobal}</p>}

      {mostrarFormulario && (
        <CitaForm 
          onGuardar={handleGuardarCita} 
          onCancelar={() => setMostrarFormulario(false)} 
        />
      )}

      {cargando ? (
        <p>Cargando citas...</p>
      ) : (
        <Table
          columns={columnas}
          data={citasFiltradas}
          emptyMessage="No hay citas registradas"
        />
      )}
    </>
  )
}

export default Citas