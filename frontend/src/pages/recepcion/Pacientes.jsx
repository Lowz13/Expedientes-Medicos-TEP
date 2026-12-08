import { useEffect, useRef, useState } from 'react'
import Table from '../../components/Table'
import Input from '../../components/Input'
import IndicadoresEstado from '../../components/IndicadoresEstado'
import Button from '../../components/Button'
import PacienteForm from '../../components/PacienteForm'
import { useAuth } from '../../auth/useAuth'
import { listarPacientes, listarTodosPacientes, crearPaciente, actualizarPaciente, cambiarEstadoPaciente, } from '../../services/pacienteService'
import { Pencil, UserRoundPlus, Search, UserRoundMinus, UserRoundCheck, } from 'lucide-react'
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

function Pacientes({ vistaAdministrativa = false }) {
  const { sesion } = useAuth()
  const esAdmin = sesion?.rol === 'ADMIN'
  const [filtroEstado, setFiltroEstado] = useState('todos')

  const [pacientes, setPacientes] = useState(null)
  const [busqueda, setBusqueda] = useState('')
  const [cargando, setCargando] = useState(true)
  const [guardando, setGuardando] = useState(false)
  const guardandoRef = useRef(false)
  const vistaRef = useRef(null)
  const [mostrarFormulario, setMostrarFormulario] = useState(false)
  const [pacienteEditando, setPacienteEditando] = useState(null)
  const [mensaje, setMensaje] = useState('')
  const [error, setError] = useState('')

  const puedeModificar = ['ADMIN', 'RECEPCIONISTA'].includes(
    sesion?.rol
  )

  useEffect(() => {
    const vista = new AbortController()
    vistaRef.current = vista
    const { signal } = vista
    const solicitud = esAdmin ? listarTodosPacientes({ signal }) : listarPacientes('', { signal })

    void solicitud.then(
      (datos) => {
        if (!signal.aborted) setPacientes(datos)
      },
      (err) => {
        if (!signal.aborted) setError(obtenerMensajeError(err))
      }
    ).finally(() => {
      if (!signal.aborted) setCargando(false)
    })

    return () => vista.abort()
  }, [esAdmin])

  const pacientesFiltrados = (pacientes ?? []).filter((paciente) => {
    if (filtroEstado === 'activos' && !paciente.activo) {
      return false
    }

    if (filtroEstado === 'suspendidos' && paciente.activo) {
      return false
    }
    const texto = [
      vistaAdministrativa ? paciente.id : null,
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

    const signal = vistaRef.current?.signal
    if (!signal || signal.aborted) return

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

        if (signal.aborted) return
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

        if (signal.aborted) return
        setPacientes((anteriores) => [...(anteriores ?? []), creado])

        setMensaje('Paciente registrado correctamente.')
      }

      setMostrarFormulario(false)
      setPacienteEditando(null)
    } catch (err) {
      if (signal.aborted) return
      setError(obtenerMensajeError(err))
    } finally {
      guardandoRef.current = false
      if (!signal.aborted) setGuardando(false)
    }
  }

  async function gestionarEstadoPaciente(paciente) {
    if (!esAdmin || guardandoRef.current) return

    const nuevoEstado = !paciente.activo
    const nombreCompleto = [paciente.nombre, paciente.apellidoPaterno, paciente.apellidoMaterno]
      .filter(Boolean)
      .join(' ')

    const confirmado = window.confirm(
      nuevoEstado
        ? `¿Deseas reactivar a ${nombreCompleto}? La reactivación no recuperará las citas previamente canceladas.`
        : `¿Deseas suspender a ${nombreCompleto}? Las citas futuras pendientes asociadas se cancelarán automáticamente. Los historiales clínicos y reportes se conservarán.`
    )

    if (!confirmado) return

    const signal = vistaRef.current?.signal
    if (!signal || signal.aborted) return

    guardandoRef.current = true
    setGuardando(true)
    setMensaje('')
    setError('')

    try {
      const actualizado = await cambiarEstadoPaciente(
        paciente.id,
        nuevoEstado
      )

      if (signal.aborted) return
      setPacientes((anteriores) =>
        anteriores.map((item) =>
          item.id === actualizado.id ? actualizado : item
        )
      )

      setMensaje(
        nuevoEstado
          ? 'Paciente reactivado correctamente.'
          : 'Paciente suspendido. Se cancelaron las citas futuras pendientes, si las había.'
      )
    } catch (err) {
      if (signal.aborted) return
      if (!err.response || err.response.status >= 500) {
        setError(nuevoEstado
          ? 'No se pudo confirmar la reactivación. Vuelve a intentarlo.'
          : 'No se pudo confirmar la suspensión y la cancelación de citas futuras. Vuelve a intentar la suspensión.')
      } else {
        setError(obtenerMensajeError(err))
      }
    } finally {
      guardandoRef.current = false
      if (!signal.aborted) setGuardando(false)
    }
  }

  const columnas = [
    ...(vistaAdministrativa ? [{ key: 'id', label: 'ID' }] : []),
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
    ...(!vistaAdministrativa ? [{ key: 'fechaNacimiento', label: 'Fecha de nacimiento' }] : []),
    {
      key: 'telefono',
      label: 'Teléfono',
    },
    {
      key: 'correo',
      label: 'Correo electrónico',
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
    ...(puedeModificar
      ? [
          {
            key: 'acciones',
            label: 'Acciones',
            render: (_, paciente) => (
              <div className="acciones-registro">
                {paciente.activo && (
                  <Button
                    variant="secondary"
                    icon={Pencil}
                    onClick={() => abrirEdicion(paciente)}
                    disabled={guardando}
                  >
                    Editar
                  </Button>
                )}

                {esAdmin && (
                  <button
                    type="button"
                    className={`boton-estado ${
                      paciente.activo ? 'suspender' : 'reactivar'
                    }`}
                    onClick={() => gestionarEstadoPaciente(paciente)}
                    disabled={guardando}
                  >
                    {paciente.activo ? (
                      <UserRoundMinus size={16} />
                    ) : (
                      <UserRoundCheck size={16} />
                    )}

                    {paciente.activo ? 'Suspender' : 'Reactivar'}
                    </button>
                  )}
                </div>
              ),
          },
        ]
      : []),
  ]

  return (
    <section>
      {vistaAdministrativa && esAdmin && pacientes && (
        <IndicadoresEstado registros={pacientes} entidad="pacientes" />
      )}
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
            placeholder={vistaAdministrativa ? 'Nombre completo o ID' : 'Nombre, apellido, teléfono o correo'}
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
            disabled={guardando || cargando}
          >
            Registrar paciente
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

      {mostrarFormulario && puedeModificar && (
        <div>
          <PacienteForm
            key={pacienteEditando?.id ?? 'nuevo'}
            paciente={pacienteEditando}
            onGuardar={guardarPaciente}
            onCancelar={cerrarFormulario}
            guardando={guardando}
            soloDatosBasicos={vistaAdministrativa}
            permitirLecturaClinica={esAdmin}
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
      ) : error && !pacientes?.length ? null : (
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