import { useEffect, useRef, useState } from 'react'
import { KeyRound, Pencil, Search, UserRoundCheck, UserRoundMinus, UserRoundPlus, UsersRound } from 'lucide-react'
import { Link } from 'react-router-dom'
import { useAuth } from '../../auth/useAuth'
import Button from '../../components/Button'
import Input from '../../components/Input'
import IndicadoresEstado from '../../components/IndicadoresEstado'
import Table from '../../components/Table'
import UsuarioForm from '../../components/UsuarioForm'
import Pacientes from '../recepcion/Pacientes'
import {
  actualizarUsuario, cambiarEstadoUsuario, crearUsuario, listarUsuarios, restablecerPasswordUsuario,
} from '../../services/usuarioService'
import '../../styles/gestionEstados.css'
import '../../styles/gestionUsuarios.css'

const ROLES = {
  ADMIN: 'Administrador',
  MEDICO: 'Médico',
  RECEPCIONISTA: 'Recepcionista',
}

function nombreCompleto(usuario) {
  return [usuario.nombre, usuario.apellidoPaterno, usuario.apellidoMaterno].filter(Boolean).join(' ')
}

function mensajeError(error) {
  const respuesta = error.response
  if (!respuesta) return 'No fue posible conectar con el servidor. Vuelve a intentarlo.'
  if (respuesta.data?.detail) return respuesta.data.detail
  if (respuesta.status === 401) return 'Tu sesión ya no es válida. Vuelve a iniciar sesión.'
  if (respuesta.status === 403) return 'No tienes permiso para realizar esta operación.'
  if (respuesta.status === 400) return 'Revisa los datos ingresados.'
  if (respuesta.status === 404) return 'La cuenta solicitada no existe.'
  return 'No se pudo completar la operación. Vuelve a intentarlo.'
}

function CuentasDelPersonal() {
  const { sesion } = useAuth()
  const [usuarios, setUsuarios] = useState(null)
  const [intento, setIntento] = useState(0)
  const [errorCarga, setErrorCarga] = useState('')
  const [busqueda, setBusqueda] = useState('')
  const [rol, setRol] = useState('')
  const [estado, setEstado] = useState('')
  const [formulario, setFormulario] = useState(null)
  const [ocupado, setOcupado] = useState(false)
  const [mensaje, setMensaje] = useState('')
  const [error, setError] = useState('')
  const vistaRef = useRef(null)
  const operandoRef = useRef(false)

  useEffect(() => {
    const vista = new AbortController()
    vistaRef.current = vista
    void listarUsuarios({ signal: vista.signal }).then(
      (datos) => {
        if (!vista.signal.aborted) setUsuarios(datos)
      },
      (err) => {
        if (!vista.signal.aborted) setErrorCarga(mensajeError(err))
      }
    )
    return () => vista.abort()
  }, [intento])

  const lista = usuarios ?? []
  const administradoresActivos = lista.filter((usuario) => usuario.activo && usuario.rol === 'ADMIN').length
  const texto = busqueda.trim().toLocaleLowerCase()
  const filtrados = lista.filter((usuario) => {
    const coincide = [usuario.id, nombreCompleto(usuario), usuario.username, usuario.correo]
      .some((valor) => valor?.toLocaleLowerCase().includes(texto))
    return coincide && (!rol || usuario.rol === rol)
      && (!estado || usuario.activo === (estado === 'activo'))
  })

  function suspenderBloqueado(usuario) {
    return usuario.activo && (usuario.id === sesion?.usuarioId
      || (usuario.rol === 'ADMIN' && administradoresActivos <= 1))
  }

  function abrirFormulario(accion, usuario = null) {
    if (operandoRef.current) return
    setError('')
    setMensaje('')
    setFormulario({ accion, usuario })
  }

  async function operar(solicitud, textoExito, cerrarFormulario = false) {
    const signal = vistaRef.current?.signal
    if (!signal || signal.aborted || operandoRef.current) return
    operandoRef.current = true
    setOcupado(true)
    setMensaje('')
    setError('')

    try {
      const usuario = await solicitud()
      if (signal.aborted) return
      if (usuario) {
        setUsuarios((anteriores) => anteriores.some((item) => item.id === usuario.id)
          ? anteriores.map((item) => item.id === usuario.id ? usuario : item)
          : [...anteriores, usuario])
      }
      if (cerrarFormulario) setFormulario(null)
      setMensaje(textoExito)
    } catch (err) {
      if (!signal.aborted) setError(mensajeError(err))
    } finally {
      operandoRef.current = false
      if (!signal.aborted) setOcupado(false)
    }
  }

  function guardarFormulario(datos) {
    const { accion, usuario } = formulario
    if (accion === 'crear') {
      void operar(() => crearUsuario(datos), 'Usuario registrado correctamente.', true)
    } else if (accion === 'editar') {
      void operar(() => actualizarUsuario(usuario.id, datos), 'Cuenta actualizada correctamente.', true)
    } else {
      void operar(
        () => restablecerPasswordUsuario(usuario.id, datos.password),
        usuario.id === sesion?.usuarioId
          ? 'Contraseña restablecida. Cierra esta sesión y vuelve a iniciar sesión.'
          : 'Contraseña restablecida. Las sesiones anteriores de la cuenta se revocaron.',
        true
      )
    }
  }

  function cambiarEstado(usuario) {
    if (operandoRef.current || suspenderBloqueado(usuario)) return
    const activar = !usuario.activo
    const nombre = nombreCompleto(usuario) || usuario.username
    let confirmacion = activar ? `¿Reactivar a ${nombre}?` : `¿Suspender a ${nombre}? Sus sesiones actuales se revocarán.`
    if (usuario.rol === 'MEDICO') {
      confirmacion += activar
        ? ' Las citas canceladas seguirán canceladas.'
        : ' Las citas futuras programadas se cancelarán automáticamente.'
    }
    if (!window.confirm(confirmacion)) return
    void operar(
      () => cambiarEstadoUsuario(usuario.id, activar),
      activar ? 'Cuenta reactivada correctamente.' : 'Cuenta suspendida correctamente.'
    )
  }

  const columnas = [
    { key: 'id', label: 'ID' },
    { key: 'nombre', label: 'Nombre completo', render: (_, usuario) => nombreCompleto(usuario) || '—' },
    { key: 'username', label: 'Nombre de usuario' },
    { key: 'correo', label: 'Correo electrónico' },
    { key: 'rol', label: 'Rol', render: (valor) => ROLES[valor] ?? valor },
    {
      key: 'activo',
      label: 'Estado',
      render: (activo) => (
        <span className={`estado-registro ${activo ? 'activo' : 'suspendido'}`}>
          {activo ? 'Activo' : 'Suspendido'}
        </span>
      ),
    },
    {
      key: 'acciones',
      label: 'Acciones',
      render: (_, usuario) => (
        <div className="acciones-registro">
          {usuario.rol === 'MEDICO' ? (
            <Link to="/medicos" state={{ busquedaMedico: usuario.username }}>Ver en Médicos</Link>
          ) : (
            <Button variant="secondary" icon={Pencil} onClick={() => abrirFormulario('editar', usuario)} disabled={ocupado}>
              Editar
            </Button>
          )}
          <Button variant="secondary" icon={KeyRound} onClick={() => abrirFormulario('password', usuario)} disabled={ocupado}>
            Restablecer contraseña
          </Button>
          {!suspenderBloqueado(usuario) && (
            <button
              className={`boton-estado ${usuario.activo ? 'suspender' : 'reactivar'}`}
              type="button"
              disabled={ocupado}
              onClick={() => cambiarEstado(usuario)}
            >
              {usuario.activo ? <UserRoundMinus size={16} aria-hidden="true" /> : <UserRoundCheck size={16} aria-hidden="true" />}
              {usuario.activo ? 'Suspender' : 'Reactivar'}
            </button>
          )}
        </div>
      ),
    },
  ]

  if (errorCarga) {
    return (
      <>
        <p className="gestionar-usuarios-error" role="alert">{errorCarga}</p>
        <Button variant="secondary" onClick={() => {
          setErrorCarga('')
          setIntento((anterior) => anterior + 1)
        }}>
          Reintentar
        </Button>
      </>
    )
  }
  if (!usuarios) return <p role="status">Cargando usuarios…</p>

  return (
    <>
      <IndicadoresEstado registros={lista} entidad="usuarios" />
      <div className="gestionar-usuarios-filtros">
        <Input
          id="buscar-usuario"
          label="Buscar usuario"
          icon={Search}
          placeholder="ID, nombre, usuario o correo"
          value={busqueda}
          onChange={(evento) => setBusqueda(evento.target.value)}
        />
        <label className="gestionar-usuarios-selector">
          Rol
          <select className="medisync-input" value={rol} onChange={(evento) => setRol(evento.target.value)}>
            <option value="">Todos los roles</option>
            {Object.entries(ROLES).map(([clave, etiqueta]) => <option key={clave} value={clave}>{etiqueta}</option>)}
          </select>
        </label>
        <label className="gestionar-usuarios-selector">
          Estado
          <select className="medisync-input" value={estado} onChange={(evento) => setEstado(evento.target.value)}>
            <option value="">Todos los estados</option>
            <option value="activo">Activo</option>
            <option value="suspendido">Suspendido</option>
          </select>
        </label>
        <Button icon={UserRoundPlus} onClick={() => abrirFormulario('crear')} disabled={ocupado}>Registrar usuario</Button>
      </div>
      {mensaje && <p role="status">{mensaje}</p>}
      {error && <p className="gestionar-usuarios-error" role="alert">{error}</p>}
      {formulario && (
        <UsuarioForm
          key={`${formulario.accion}-${formulario.usuario?.id ?? 'nuevo'}`}
          accion={formulario.accion}
          usuario={formulario.usuario}
          ocupado={ocupado}
          onGuardar={guardarFormulario}
          onCerrar={() => setFormulario(null)}
        />
      )}
      <Table columns={columnas} data={filtrados} emptyMessage="No se encontraron usuarios." />
    </>
  )
}

function Usuarios() {
  const [seccion, setSeccion] = useState('usuarios')
  const [pacientesVisitado, setPacientesVisitado] = useState(false)

  return (
    <section>
      <h2 className="gestionar-usuarios-titulo"><UsersRound size={24} aria-hidden="true" />Gestión de usuarios</h2>
      <div className="filtros-estado" role="group" aria-label="Secciones de gestión">
        <button
          className={seccion === 'usuarios' ? 'seleccionado' : ''}
          type="button"
          aria-pressed={seccion === 'usuarios'}
          aria-controls="gestion-cuentas"
          onClick={() => setSeccion('usuarios')}
        >
          Usuarios del sistema
        </button>
        <button
          className={seccion === 'pacientes' ? 'seleccionado' : ''}
          type="button"
          aria-pressed={seccion === 'pacientes'}
          aria-controls="gestion-pacientes"
          onClick={() => {
            setPacientesVisitado(true)
            setSeccion('pacientes')
          }}
        >
          Pacientes
        </button>
      </div>
      <div id="gestion-cuentas" hidden={seccion !== 'usuarios'}><CuentasDelPersonal /></div>
      <div id="gestion-pacientes" hidden={seccion !== 'pacientes'}>
        {pacientesVisitado && <Pacientes vistaAdministrativa />}
      </div>
    </section>
  )
}

export default Usuarios
