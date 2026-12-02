import { useState } from 'react'
import Table from '../../components/Table'
import Input from '../../components/Input'
import Button from '../../components/Button'
import MedicoForm from '../../components/MedicoForm'
import { useAuth } from '../../auth/useAuth'

const medicosIniciales = [
  {
    id: 'demo-medico-1',
    nombre: 'Carlos',
    apellidoPaterno: 'Ramírez',
    apellidoMaterno: 'López',
    telefono: '5512345678',
    especialidad: 'Medicina general',
    cedulaProfesional: '12345678',
    username: 'carlos.ramirez',
    correo: 'carlos@example.com',
    horarios: [
      'Lunes 09:00-14:00',
      'Miércoles 09:00-14:00',
    ],
    activo: true,
  },
  {
    id: 'demo-medico-2',
    nombre: 'Laura',
    apellidoPaterno: 'García',
    apellidoMaterno: 'Martínez',
    telefono: '5587654321',
    especialidad: 'Pediatría',
    cedulaProfesional: '87654321',
    username: 'laura.garcia',
    correo: 'laura@example.com',
    horarios: [
      'Martes 10:00-15:00',
      'Jueves 10:00-15:00',
    ],
    activo: true,
  },
]

function Medicos() {
  const { sesion } = useAuth()

  const esAdmin = sesion?.rol === 'ADMIN'

  const [medicos, setMedicos] = useState(medicosIniciales)
  const [busqueda, setBusqueda] = useState('')
  const [mostrarFormulario, setMostrarFormulario] = useState(false)
  const [medicoEditando, setMedicoEditando] = useState(null)
  const [mensaje, setMensaje] = useState('')

  const medicosFiltrados = medicos.filter((medico) => {
    const texto = [
      medico.nombre,
      medico.apellidoPaterno,
      medico.apellidoMaterno,
      medico.especialidad,
      medico.cedulaProfesional,
      medico.username,
    ]
      .join(' ')
      .toLowerCase()

    return texto.includes(busqueda.trim().toLowerCase())
  })

  function abrirRegistro() {
    if (!esAdmin) return

    setMedicoEditando(null)
    setMostrarFormulario(true)
    setMensaje('')
  }

  function abrirEdicion(medico) {
    if (!esAdmin) return

    setMedicoEditando(medico)
    setMostrarFormulario(true)
    setMensaje('')
  }

  function cerrarFormulario() {
    setMostrarFormulario(false)
    setMedicoEditando(null)
  }

  function guardarMedico(datos) {
    if (!esAdmin) return

    // La contraseña nunca se conserva en los datos de la tabla.
    const { password, ...datosPublicos } = datos
    void password

    if (medicoEditando) {
      setMedicos((anteriores) =>
        anteriores.map((medico) =>
          medico.id === medicoEditando.id
            ? { ...medico, ...datosPublicos }
            : medico
        )
      )

      setMensaje('Médico actualizado en la demostración.')
    } else {
      const nuevoMedico = {
        ...datosPublicos,
        id: `demo-medico-${crypto.randomUUID()}`,
        activo: true,
      }

      setMedicos((anteriores) => [
        ...anteriores,
        nuevoMedico,
      ])

      setMensaje('Médico registrado en la demostración.')
    }

    cerrarFormulario()
  }

  const columnas = [
    {
      key: 'nombre',
      label: 'Nombre completo',
      render: (_, medico) =>
        [
          medico.nombre,
          medico.apellidoPaterno,
          medico.apellidoMaterno,
        ]
          .filter(Boolean)
          .join(' '),
    },
    {
      key: 'especialidad',
      label: 'Especialidad',
    },
    {
      key: 'cedulaProfesional',
      label: 'Cédula profesional',
    },
    {
      key: 'telefono',
      label: 'Teléfono',
    },
    {
      key: 'correo',
      label: 'Correo electrónico',
    },
    {
      key: 'horarios',
      label: 'Horarios',
      render: (horarios) =>
        Array.isArray(horarios) && horarios.length > 0
          ? horarios.join(', ')
          : 'Sin horarios registrados',
    },
    ...(esAdmin
      ? [
          {
            key: 'acciones',
            label: 'Acciones',
            render: (_, medico) => (
              <Button
                variant="secondary"
                onClick={() => abrirEdicion(medico)}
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
        <div
          style={{
            flex: '1 1 260px',
            maxWidth: '440px',
          }}
        >
          <Input
            id="buscar-medico"
            label="Buscar médico"
            placeholder="Nombre, especialidad o cédula"
            value={busqueda}
            onChange={(evento) =>
              setBusqueda(evento.target.value)
            }
          />
        </div>

        {esAdmin && (
          <Button onClick={abrirRegistro}>
            + Registrar médico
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
        Vista de demostración: los médicos son ficticios
        y los cambios todavía no se guardan en la base de datos.
      </p>

      {mensaje && (
        <p
          role="status"
          style={{ marginBottom: '16px' }}
        >
          {mensaje}
        </p>
      )}

      {mostrarFormulario && esAdmin && (
        <MedicoForm
          key={medicoEditando?.id ?? 'nuevo'}
          medico={medicoEditando}
          onGuardar={guardarMedico}
          onCancelar={cerrarFormulario}
        />
      )}

      <Table
        columns={columnas}
        data={medicosFiltrados}
        emptyMessage="No se encontraron médicos."
      />
    </section>
  )
}

export default Medicos