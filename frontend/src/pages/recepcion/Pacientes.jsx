import { useState } from 'react'
import Table from '../../components/Table'
import Input from '../../components/Input'
import Button from '../../components/Button'
import PacienteForm from '../../components/PacienteForm'
import { useAuth } from '../../auth/useAuth'

const pacientesIniciales = [
  {
    id: 'demo-1',
    nombre: 'Ana',
    apellidoPaterno: 'López',
    apellidoMaterno: 'García',
    fechaNacimiento: '1995-04-12',
    telefono: '5512345678',
    correo: 'ana@example.com',
    alergias: '',
    antecedentes: '',
  },
  {
    id: 'demo-2',
    nombre: 'Carlos',
    apellidoPaterno: 'Ramírez',
    apellidoMaterno: 'Pérez',
    fechaNacimiento: '1988-09-22',
    telefono: '5587654321',
    correo: 'carlos@example.com',
    alergias: '',
    antecedentes: '',
  },
]

function Pacientes() {
  const { sesion } = useAuth()

  const [pacientes, setPacientes] = useState(pacientesIniciales)
  const [busqueda, setBusqueda] = useState('')
  const [mostrarFormulario, setMostrarFormulario] = useState(false)
  const [pacienteEditando, setPacienteEditando] = useState(null)
  const [mensaje, setMensaje] = useState('')

  const puedeModificar = ['ADMIN', 'RECEPCIONISTA'].includes(
    sesion?.rol
  )

  const pacientesFiltrados = pacientes.filter((paciente) => {
    const texto = [
      paciente.nombre,
      paciente.apellidoPaterno,
      paciente.apellidoMaterno,
      paciente.telefono,
      paciente.correo,
    ]
      .join(' ')
      .toLowerCase()

    return texto.includes(busqueda.trim().toLowerCase())
  })

  function abrirRegistro() {
    setPacienteEditando(null)
    setMostrarFormulario(true)
    setMensaje('')
  }

  function abrirEdicion(paciente) {
    if (!puedeModificar) return

    setPacienteEditando(paciente)
    setMostrarFormulario(true)
    setMensaje('')
  }

  function cerrarFormulario() {
    setMostrarFormulario(false)
    setPacienteEditando(null)
  }

  function guardarPaciente(datos) {
    if (!puedeModificar) return

    if (pacienteEditando) {
      setPacientes((anteriores) =>
        anteriores.map((paciente) =>
          paciente.id === pacienteEditando.id
            ? { ...paciente, ...datos }
            : paciente
        )
      )

      setMensaje('Paciente actualizado en la demostración.')
    } else {
      const nuevoPaciente = {
        ...datos,
        id: `demo-${crypto.randomUUID()}`,
      }

      setPacientes((anteriores) => [
        ...anteriores,
        nuevoPaciente,
      ])

      setMensaje('Paciente registrado en la demostración.')
    }

    cerrarFormulario()
  }

  const columnas = [
    {
      key: 'nombre',
      label: 'Nombre completo',
      render: (_, paciente) =>
        [
          paciente.nombre,
          paciente.apellidoPaterno,
          paciente.apellidoMaterno,
        ].join(' '),
    },
    {
      key: 'fechaNacimiento',
      label: 'Fecha de nacimiento',
    },
    {
      key: 'telefono',
      label: 'Teléfono',
    },
    {
      key: 'correo',
      label: 'Correo electrónico',
    },
    ...(puedeModificar
      ? [
          {
            key: 'acciones',
            label: 'Acciones',
            render: (_, paciente) => (
              <Button
                variant="secondary"
                onClick={() => abrirEdicion(paciente)}
              >
                Editar
              </Button>
            ),
          },
        ]
      : []),
  ]

  return (
    <section>
      <div
        style={{
          display: 'flex',
          flexWrap: 'wrap',
          alignItems: 'flex-end',
          justifyContent: 'space-between',
          gap: '16px',
          marginBottom: '20px',
        }}
      >
        <div style={{ flex: '1 1 260px', maxWidth: '440px' }}>
          <Input
            id="buscar-paciente"
            label="Buscar paciente"
            placeholder="Nombre, apellido, teléfono o correo"
            value={busqueda}
            onChange={(evento) =>
              setBusqueda(evento.target.value)
            }
          />
        </div>

        {puedeModificar && (
          <Button onClick={abrirRegistro}>
            + Registrar paciente
          </Button>
        )}
      </div>

      <p
        style={{
          color: 'var(--color-muted)',
          marginBottom: '16px',
          fontSize: '14px',
        }}
      >
        Vista de demostración: los registros son ficticios
        y no se guardan todavía en la base de datos.
      </p>

      {mensaje && (
        <p role="status" style={{ marginBottom: '16px' }}>
          {mensaje}
        </p>
      )}

      {mostrarFormulario && puedeModificar && (
        <PacienteForm
          key={pacienteEditando?.id ?? 'nuevo'}
          paciente={pacienteEditando}
          onGuardar={guardarPaciente}
          onCancelar={cerrarFormulario}
        />
      )}

      <Table
        columns={columnas}
        data={pacientesFiltrados}
        emptyMessage="No se encontraron pacientes."
      />
    </section>
  )
}

export default Pacientes