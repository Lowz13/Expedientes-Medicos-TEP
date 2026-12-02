import { useState, useEffect } from 'react'
import Table from '../../components/Table'

const historialMock = [
  { id: '1', fecha: '2026-10-15', medico: 'Dr. Martínez', motivo: 'Dolor de cabeza', diagnostico: 'Migraña', tratamiento: 'Reposo' },
  { id: '2', fecha: '2026-09-02', medico: 'Dra. García', motivo: 'Revisión anual', diagnostico: 'Paciente sano', tratamiento: 'Ninguno' },
  { id: '3', fecha: '2026-07-20', medico: 'Dr. Martínez', motivo: 'Dolor abdominal', diagnostico: 'Gastritis leve', tratamiento: 'Omeprazol' }
]

function Historial() {
  const [historial, setHistorial] = useState([])
  const [cargando, setCargando] = useState(true)

  useEffect(() => {
    setTimeout(() => {
      setHistorial(historialMock)
      setCargando(false)
    }, 300)
  }, [])

  const columnas = [
    { key: 'fecha', label: 'Fecha' },
    { key: 'medico', label: 'Médico' },
    { key: 'motivo', label: 'Motivo de consulta' },
    { key: 'diagnostico', label: 'Diagnóstico' },
    { key: 'tratamiento', label: 'Tratamiento' },
  ]

  return (
    <>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '1rem' }}>
        <h2>Historial clínico del paciente</h2>
      </div>

      {/* NUEVO: Aviso visual de datos de demostración */}
      <div style={{ 
        backgroundColor: '#fff3cd', 
        color: '#856404', 
        padding: '0.75rem', 
        borderRadius: '4px', 
        marginBottom: '1rem',
        border: '1px solid #ffeeba',
        fontSize: '0.9rem'
      }}>
        <strong>Nota:</strong> Los datos mostrados a continuación son de demostración. La conexión real con la base de datos se realizará en la tarea FB-06.
      </div>

      <p style={{ marginBottom: '1rem', color: 'var(--color-muted)' }}>
        Consulta el expediente médico y las notas de consultas anteriores.
      </p>

      {cargando ? (
        <p>Cargando historial...</p>
      ) : (
        <Table
          columns={columnas}
          data={historial}
          emptyMessage="Este paciente no tiene consultas registradas."
        />
      )}
    </>
  )
}

export default Historial