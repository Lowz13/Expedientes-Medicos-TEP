import { useEffect, useRef, useState } from 'react'
import { useLocation } from 'react-router-dom'
import Table from '../../components/Table'
import Input from '../../components/Input'
import Button from '../../components/Button'
import MedicoForm from '../../components/MedicoForm'
import { useAuth } from '../../auth/useAuth'
import { listarMedicos, listarTodosMedicos, crearMedico, actualizarMedico, cambiarEstadoMedico, } from '../../services/medicoService'
import { Pencil, Search, UserRoundPlus, UserRoundMinus, UserRoundCheck, } from 'lucide-react'
import { diasLaborales } from '../../utils/horariosLaborales'
import '../../styles/gestionEstados.css'

function obtenerMensajeError(error) {
  const estado = error.response?.status

  if (estado === 401) {
    return 'La sesión expiró o no es válida. Inicia sesión nuevamente.'
  }

  if (estado === 403) {
    return 'No tienes permisos para realizar esta operación.'
  }

  if (estado === 400) {
    return error.response.data?.detail || 'Los datos enviados no son válidos. Revisa el formulario.'
  }

  if (estado === 409) {
    return error.response.data?.detail || 'El nombre de usuario, correo o cédula profesional ya está registrado.'
  }

  if (!error.response) {
    return 'No fue posible conectar con el servidor. Verifica que Spring Boot esté encendido.'
  }

  return 'Ocurrió un error al procesar la solicitud.'
}

function Medicos() {
  const { sesion } = useAuth()
  const { state } = useLocation()
  const esAdmin = sesion?.rol === 'ADMIN'

  const [medicos, setMedicos] = useState([])
  const [busqueda, setBusqueda] = useState(() => esAdmin ? state?.busquedaMedico ?? '' : '')
  const [cargando, setCargando] = useState(true)
  const [guardando, setGuardando] = useState(false)
  const guardandoRef = useRef(false)
  const [mostrarFormulario, setMostrarFormulario] = useState(() => esAdmin && state?.registrarMedico === true)
  const [medicoEditando, setMedicoEditando] = useState(null)
  const [mensaje, setMensaje] = useState('')
  const [error, setError] = useState('')
  const [filtroEstado, setFiltroEstado] = useState('todos')

  useEffect(() => {
    let activo = true

    async function cargarMedicos() {
      setCargando(true)
      setError('')

      try {
        const datos = esAdmin
          ? await listarTodosMedicos()
          : await listarMedicos()

        if (activo) {
          setMedicos(datos)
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

    cargarMedicos()

    return () => {
      activo = false
    }
  }, [esAdmin])

  // Conservamos la búsqueda flexible de FA-06.
  const medicosFiltrados = medicos.filter((medico) => {
    if (filtroEstado === 'activos' && !medico.activo) {
      return false
    }

    if (filtroEstado === 'suspendidos' && medico.activo) {
      return false
    }

    const texto = [
      medico.nombre,
      medico.apellidoPaterno,
      medico.apellidoMaterno,
      medico.especialidad,
      medico.cedulaProfesional,
      medico.username,
    ]
      .filter(Boolean)
      .join(' ')
      .toLowerCase()

    return texto.includes(busqueda.trim().toLowerCase())
  })

  function abrirRegistro() {
    if (!esAdmin || guardando) return

    setMedicoEditando(null)
    setMostrarFormulario(true)
    setMensaje('')
    setError('')
  }

  function abrirEdicion(medico) {
    if (!esAdmin || guardando) return

    setMedicoEditando(medico)
    setMostrarFormulario(true)
    setMensaje('')
    setError('')
  }

  function cerrarFormulario() {
    if (guardando) return

    setMostrarFormulario(false)
    setMedicoEditando(null)
  }

  async function guardarMedico(datos) {
    if (!esAdmin || guardandoRef.current) return

    guardandoRef.current = true
    setGuardando(true)
    setMensaje('')
    setError('')

    try {
      if (medicoEditando) {
        // Si no se proporciona una nueva contraseña,
        // el backend conserva la contraseña actual.
        const datosActualizados = {
          ...datos,
          password: datos.password || null,
        }

        const actualizado = await actualizarMedico(
          medicoEditando.id,
          datosActualizados
        )

        setMedicos((anteriores) =>
          anteriores.map((medico) =>
            medico.id === actualizado.id
              ? actualizado
              : medico
          )
        )

        setMensaje('Médico actualizado correctamente.')
      } else {
        // La contraseña se envía directamente al backend.
        // No se almacena en el listado de médicos de React.
        const creado = await crearMedico(datos)

        setMedicos((anteriores) => [
          ...anteriores,
          creado,
        ])

        setMensaje('Médico registrado correctamente.')
      }

      setMostrarFormulario(false)
      setMedicoEditando(null)
    } catch (err) {
      setError(obtenerMensajeError(err))
    } finally {
      guardandoRef.current = false
      setGuardando(false)
    }
  }

  async function gestionarEstadoMedico(medico) {
    if (!esAdmin || guardandoRef.current) return

    const nuevoEstado = !medico.activo
    const nombreCompleto = [medico.nombre, medico.apellidoPaterno, medico.apellidoMaterno]
      .filter(Boolean)
      .join(' ')

    const confirmado = window.confirm(
      nuevoEstado
        ? `¿Deseas reactivar a ${nombreCompleto}? La reactivación no recuperará las citas previamente canceladas.`
        : `¿Deseas suspender a ${nombreCompleto}? Las citas futuras pendientes asociadas se cancelarán automáticamente. Los historiales clínicos y reportes se conservarán.`
    )

    if (!confirmado) return

    guardandoRef.current = true
    setGuardando(true)
    setMensaje('')
    setError('')

    try {
      const actualizado = await cambiarEstadoMedico(
        medico.id,
        nuevoEstado
      )

      setMedicos((anteriores) =>
        anteriores.map((item) =>
          item.id === actualizado.id ? actualizado : item
        )
      )

      setMensaje(
        nuevoEstado
          ? 'Médico reactivado correctamente.'
          : 'Médico suspendido. Se cancelaron las citas futuras pendientes, si las había.'
      )
    } catch (err) {
      if (!err.response || err.response.status >= 500) {
        setError(nuevoEstado
          ? 'No se pudo confirmar la reactivación. Vuelve a intentarlo.'
          : 'No se pudo confirmar la suspensión y la cancelación de citas futuras. Vuelve a intentar la suspensión.')
      } else {
        setError(obtenerMensajeError(err))
      }
    } finally {
      guardandoRef.current = false
      setGuardando(false)
    }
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
      key: 'horariosLaborales',
      label: 'Horarios',
      render: (horarios, medico) => horarios?.length ? (
        <div>
          {diasLaborales.map(([dia, nombre]) => {
            const intervalos = horarios.filter((horario) => horario.dia === dia)
            return intervalos.length > 0 && (
              <div key={dia}>
                <strong>{nombre}</strong> {intervalos.map(({ horaInicio, horaFin }) => `${horaInicio}–${horaFin}`).join(', ')}
              </div>
            )
          })}
        </div>
      ) : (
        <div>
          <strong>Requiere configuración por ADMIN</strong>
          {medico.horarios?.length > 0 && <div>{medico.horarios.join(', ')}</div>}
        </div>
      ),
    },

    {
      key: 'activo',
      label: 'Estado',
      render: (activo) => (
        <span
          className={`estado-registro ${
            activo ? 'activo' : 'suspendido'
          }`}
        >
          {activo ? 'Activo' : 'Suspendido'}
        </span>
      ),
    },

    ...(esAdmin
      ? [
          {
            key: 'acciones',
            label: 'Acciones',
            render: (_, medico) => (
              <div className="acciones-registro">
                {medico.activo && (
                  <Button
                    variant="secondary"
                    icon={Pencil}
                    onClick={() => abrirEdicion(medico)}
                    disabled={guardando}
                  >
                    Editar
                  </Button>
                )}

                <button
                  type="button"
                  className={`boton-estado ${
                    medico.activo ? 'suspender' : 'reactivar'
                  }`}
                  onClick={() => gestionarEstadoMedico(medico)}
                  disabled={guardando}
                >
                  {medico.activo ? (
                    <UserRoundMinus size={16} />
                  ) : (
                    <UserRoundCheck size={16} />
                  )}

                  {medico.activo ? 'Suspender' : 'Reactivar'}
                </button>
              </div>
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
            icon={Search}
            placeholder="Nombre, especialidad o cédula"
            value={busqueda}
            onChange={(evento) =>
              setBusqueda(evento.target.value)
            }
          />
        </div>

        {esAdmin && (
          <Button
            icon={UserRoundPlus}
            onClick={abrirRegistro}
            disabled={guardando}
          >
            Registrar médico
          </Button>
        )}
      </div>

      {esAdmin && (
        <div className="filtros-estado">
          {[
            ['todos', 'Todos'],
            ['activos', 'Activos'],
            ['suspendidos', 'Suspendidos'],
          ].map(([valor, etiqueta]) => (
            <button
              key={valor}
              type="button"
              className={filtroEstado === valor ? 'seleccionado' : ''}
              onClick={() => setFiltroEstado(valor)}
            >
              {etiqueta}
            </button>
          ))}
        </div>
      )}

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

      {mostrarFormulario && esAdmin && (
        <div>
          <MedicoForm
            key={medicoEditando?.id ?? 'nuevo'}
            medico={medicoEditando}
            onGuardar={guardarMedico}
            onCancelar={cerrarFormulario}
            guardando={guardando}
          />

          {guardando && (
            <p role="status">
              Guardando médico en el servidor...
            </p>
          )}
        </div>
      )}

      {cargando ? (
        <p role="status">Cargando médicos...</p>
      ) : error && medicos.length === 0 ? null : (
        <Table
          columns={columnas}
          data={medicosFiltrados}
          emptyMessage="No se encontraron médicos."
        />
      )}
    </section>
  )
}

export default Medicos