import { Link } from 'react-router-dom'
import EstadoVisibleCita from '../../components/EstadoVisibleCita'
import useHoraCitas from '../../hooks/useHoraCitas'
import { ordenarCitas, puedeAtenderCita } from '../../utils/estadoCita'
import Table from '../../components/Table'
import { getCitas } from '../../services/citaService'
import { listarTodosPacientes } from '../../services/pacienteService'
import { CalendarCheck, ClipboardList, FilePlus2 } from 'lucide-react'
import useConsultaAlVolver from '../../hooks/useConsultaAlVolver'
import { formatearIntervaloCita } from '../../utils/formatoFecha'

async function consultarAgenda(signal) {
  const [citas, pacientes] = await Promise.all([
    getCitas({ signal }),
    listarTodosPacientes({ signal }),
  ])
  return { citas, pacientes }
}

function Agenda() {
  const { datos, cargando, error } = useConsultaAlVolver(consultarAgenda)
  const { citas = [], pacientes = [] } = datos ?? {}
  const ahora = useHoraCitas(citas)
  const sinPermiso = [401, 403].includes(error?.response?.status)

  const columnas = [
    { key: 'fechaHora', label: 'Fecha y horario', render: (fechaHora, cita) => formatearIntervaloCita(fechaHora, cita.duracionMinutos), },
    { 
      key: 'paciente', 
      label: 'Paciente',
      render: (_, cita) => {
        const paciente = pacientes.find(p => p.id === cita.pacienteId)

        return paciente
          ? [paciente.nombre, paciente.apellidoPaterno, paciente.apellidoMaterno]
              .filter(Boolean)
              .join(' ')
      : `ID: ${cita.pacienteId}`
      }
    },
    { 
      key: 'motivo',
      label: 'Motivo consulta',
      render: (motivo) => motivo || 'No especificado'
    },
    { 
      key: 'estado', 
      label: 'Estado',
      render: (_, cita) => <EstadoVisibleCita cita={cita} ahora={ahora} />,
    },
    {
      key: 'acciones',
      label: 'Acciones',
      render: (_, cita) => {
        if (puedeAtenderCita(cita, ahora)) {
          return (
            <Link className="medisync-button medisync-button--secondary"
              to={`/consultas?citaId=${encodeURIComponent(cita.id)}`}>
              <FilePlus2 size={18} aria-hidden="true" /> Atender cita
            </Link>
          )
        }
        if (cita.estado === 'ATENDIDA') {
          return (
            <Link className="medisync-button medisync-button--secondary" to="/historial"
              state={{ pacienteId: cita.pacienteId, citaId: cita.id }}>
              <ClipboardList size={18} aria-hidden="true" /> Ver consulta vinculada
            </Link>
          )
        }
        return null
      },
    },
  ]

  return (
    <>
      {/* Punto 6: Título actualizado */}
      <h2 style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}> <CalendarCheck size={24} aria-hidden="true" />Mi agenda médica</h2>

      {error && (
        <p style={{ color: 'var(--color-error)' }}>
          {sinPermiso ? 'No tienes autorización para ver tu agenda.'
            : 'Error al cargar la agenda. Verifica la conexión con el servidor.'}
        </p>
      )}

      {cargando && !datos ? (
        <p>Cargando agenda...</p>
      ) : (
        <Table
          columns={columnas}
          data={ordenarCitas(citas, ahora)}
          emptyMessage="No tienes citas registradas"
        />
      )}

      <p style={{ marginTop: '1rem', color: 'var(--color-muted)', fontStyle: 'italic' }}>
        Puedes registrar una consulta a partir de la hora de inicio de la cita. Para cambiar o cancelar citas, contacta a recepción.
      </p>
    </>
  )
}

export default Agenda