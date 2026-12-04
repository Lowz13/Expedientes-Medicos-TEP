import { useEffect, useRef, useState } from 'react'
import Table from '../../components/Table'
import Input from '../../components/Input'
import Button from '../../components/Button'
import PacienteForm from '../../components/PacienteForm'
import { useAuth } from '../../auth/useAuth'
import {
  listarPacientes,
  crearPaciente,
  actualizarPaciente,
} from '../../services/pacienteService'
import { Pencil, UserRoundPlus, Search } from 'lucide-react'

function obtenerMensajeError(error) {
  const estado = error.response?.status

  if (estado === 401) {
    return 'La sesión expiró o no es válida. Inicia sesión nuevamente.'
  }

  if (estado === 403) {
    return 'No tienes permisos para realizar esta operación.'
  }

  if (estado === 400) {
    return 'Los datos enviados no son válidos. Revisa el formulario.'
  }

  if (estado === 409) {
    return 'Ya existe un registro con esos datos.'
  }

  if (!error.response) {
    return 'No fue posible conectar con el servidor. Verifica que Spring Boot esté encendido.'
  }

  return 'Ocurrió un error al procesar la solicitud.'
}

function Pacientes() {
  const { sesion } = useAuth()

  const [pacientes, setPacientes] = useState([])
  const [busqueda, setBusqueda] = useState('')
  const [cargando, setCargando] = useState(true)
  const [guardando, setGuardando] = useState(false)
  const guardandoRef = useRef(false)
  const [mostrarFormulario, setMostrarFormulario] = useState(false)
  const [pacienteEditando, setPacienteEditando] = useState(null)
  const [mensaje, setMensaje] = useState('')
  const [error, setError] = useState('')

  const puedeModificar = ['ADMIN', 'RECEPCIONISTA'].includes(
    sesion?.rol
  )

  useEffect(() => {
    let activo = true

    async function cargarPacientes() {
      setCargando(true)
      setError('')

      try {
        const datos = await listarPacientes()

        if (activo) {
          setPacientes(datos)
        }
      } catch (err) {
        if (activo) {
          setError(obtenerMensajeError(err))
        }
      } finally {
        if (activo) {
          setCargando(false)
        }
      }
    }

    cargarPacientes()

    return () => {
      activo = false
    }
  }, [])

  const pacientesFiltrados = pacientes.filter((paciente) => {
    const texto = [
      paciente.nombre,
      paciente.apellidoPaterno,
      paciente.apellidoMaterno,
      paciente.telefono,
      paciente.correo,
    ]
      .filter(Boolean)
      .join(' ')
      .toLowerCase()

    return texto.includes(busqueda.trim().toLowerCase())
  })

  function abrirRegistro() {
    if (!puedeModificar) return

    setPacienteEditando(null)
    setMostrarFormulario(true)
    setMensaje('')
    setError('')
  }

  function abrirEdicion(paciente) {
    if (!puedeModificar) return

    setPacienteEditando(paciente)
    setMostrarFormulario(true)
    setMensaje('')
    setError('')
  }

  function cerrarFormulario() {
    if (guardando) return

    setMostrarFormulario(false)
    setPacienteEditando(null)
  }

  async function guardarPaciente(datos) {
    if (!puedeModificar || guardandoRef.current) return

    guardandoRef.current = true
    setGuardando(true)
    setMensaje('')
    setError('')

    try {
      if (pacienteEditando) {
        const actualizado = await actualizarPaciente(
          pacienteEditando.id,
          datos
        )

        setPacientes((anteriores) =>
          anteriores.map((paciente) =>
            paciente.id === actualizado.id
              ? actualizado
              : paciente
          )
        )

        setMensaje('Paciente actualizado correctamente.')
      } else {
        const creado = await crearPaciente(datos)

        setPacientes((anteriores) => [...anteriores, creado])

        setMensaje('Paciente registrado correctamente.')
      }

      setMostrarFormulario(false)
      setPacienteEditando(null)
    } catch (err) {
      setError(obtenerMensajeError(err))
    } finally {
      guardandoRef.current = false
      setGuardando(false)
    }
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
        ]
          .filter(Boolean)
          .join(' '),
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
                icon={Pencil}
                onClick={() => abrirEdicion(paciente)}
                disabled={guardando}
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
            icon={Search}
            placeholder="Nombre, apellido, teléfono o correo"
            value={busqueda}
            onChange={(evento) =>
              setBusqueda(evento.target.value)
            }
          />
        </div>

        {puedeModificar && (
          <Button
            icon={UserRoundPlus}
            onClick={abrirRegistro}
            disabled={guardando}
          >
            Registrar paciente
          </Button>
        )}
      </div>

      {mensaje && (
        <p role="status" style={{ marginBottom: '16px' }}>
          {mensaje}
        </p>
      )}

      {error && (
        <p
          role="alert"
          style={{
            color: 'var(--color-error)',
            marginBottom: '16px',
          }}
        >
          {error}
        </p>
      )}

      {mostrarFormulario && puedeModificar && (
        <div>
          <PacienteForm
            key={pacienteEditando?.id ?? 'nuevo'}
            paciente={pacienteEditando}
            onGuardar={guardarPaciente}
            onCancelar={cerrarFormulario}
            guardando={guardando}
          />

          {guardando && (
            <p role="status">
              Guardando paciente en el servidor...
            </p>
          )}
        </div>
      )}

      {cargando ? (
        <p role="status">Cargando pacientes...</p>
      ) : error && pacientes.length === 0 ? null : (
        <Table
          columns={columnas}
          data={pacientesFiltrados}
          emptyMessage="No se encontraron pacientes."
        />
      )}
    </section>
  )
}

export default Pacientes