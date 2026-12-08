import { useState } from 'react'
import { KeyRound, Save, X } from 'lucide-react'
import { Link } from 'react-router-dom'
import Button from './Button'
import Input from './Input'
import { fechaLocal } from '../utils/formatoFecha'

const campos = [
  { name: 'nombre', label: 'Nombre' },
  { name: 'apellidoPaterno', label: 'Apellido paterno' },
  { name: 'apellidoMaterno', label: 'Apellido materno', opcional: true },
  { name: 'fechaNacimiento', label: 'Fecha de nacimiento', type: 'date' },
  { name: 'telefono', label: 'Teléfono', type: 'tel' },
  { name: 'username', label: 'Nombre de usuario' },
  { name: 'correo', label: 'Correo electrónico', type: 'email' },
]

function UsuarioForm({ accion, usuario, ocupado, onGuardar, onCerrar }) {
  const cambiaPassword = accion === 'password'
  const esAlta = accion === 'crear'
  const pidePassword = cambiaPassword || esAlta
  const [datos, setDatos] = useState(() => Object.fromEntries(
    campos.map(({ name }) => [name, usuario?.[name] ?? ''])
  ))
  const [rol, setRol] = useState('RECEPCIONISTA')
  const [password, setPassword] = useState('')
  const [confirmacion, setConfirmacion] = useState('')
  const [error, setError] = useState('')

  function guardar(evento) {
    evento.preventDefault()
    if (ocupado) return

    if (!cambiaPassword && !/^[a-zA-Z0-9._]{4,30}$/.test(datos.username.trim())) {
      setError('El nombre de usuario debe tener de 4 a 30 letras, números, puntos o guiones bajos.')
      return
    }
    if (!cambiaPassword && datos.fechaNacimiento >= fechaLocal()) {
      setError('La fecha de nacimiento debe ser anterior a hoy.')
      return
    }
    if (pidePassword && (password.trim().length === 0 || password.length < 8 || new TextEncoder().encode(password).length > 72)) {
      setError('La contraseña debe tener al menos 8 caracteres y ocupar como máximo 72 bytes.')
      return
    }
    if (pidePassword && password !== confirmacion) {
      setError('Las contraseñas no coinciden.')
      return
    }
    if (cambiaPassword && !window.confirm(`¿Restablecer la contraseña de ${usuario.username}? Sus sesiones actuales se revocarán.`)) {
      return
    }

    setError('')
    if (cambiaPassword) {
      onGuardar({ password })
      return
    }
    const datosNormalizados = Object.fromEntries(Object.entries(datos).map(([campo, valor]) => [campo, valor.trim()]))
    onGuardar(esAlta ? { ...datosNormalizados, rol, password } : datosNormalizados)
  }

  const titulo = cambiaPassword ? 'Restablecer contraseña' : esAlta ? 'Registrar usuario' : 'Editar usuario'

  return (
    <section className="gestionar-usuarios-formulario" aria-labelledby="titulo-formulario-usuario">
      <h3 id="titulo-formulario-usuario">{titulo}</h3>
      {usuario && <p>{usuario.username}</p>}
      <form onSubmit={guardar}>
        <div className="gestionar-usuarios-campos">
          {!cambiaPassword && campos.map(({ name, label, type, opcional }) => (
            <Input
              key={name}
              id={`usuario-${name}`}
              name={name}
              label={label}
              type={type}
              required={!opcional}
              value={datos[name]}
              disabled={ocupado}
              onChange={(evento) => {
                const { value } = evento.target
                setDatos((anterior) => ({ ...anterior, [name]: value }))
              }}
            />
          ))}
          {esAlta && (
            <label className="gestionar-usuarios-selector">
              Rol
              <select className="medisync-input" value={rol} onChange={(evento) => setRol(evento.target.value)} disabled={ocupado}>
                <option value="RECEPCIONISTA">Recepcionista</option>
                <option value="ADMIN">Administrador</option>
              </select>
            </label>
          )}
          {pidePassword && (
            <>
              <Input
                id="usuario-password"
                label="Nueva contraseña"
                type="password"
                autoComplete="new-password"
                icon={KeyRound}
                value={password}
                onChange={(evento) => setPassword(evento.target.value)}
                disabled={ocupado}
                required
              />
              <Input
                id="usuario-confirmacion"
                label="Confirmar contraseña"
                type="password"
                autoComplete="new-password"
                icon={KeyRound}
                value={confirmacion}
                onChange={(evento) => setConfirmacion(evento.target.value)}
                disabled={ocupado}
                required
              />
            </>
          )}
        </div>
        {error && <p className="gestionar-usuarios-error" role="alert">{error}</p>}
        <div className="acciones-registro">
          <Button type="submit" icon={cambiaPassword ? KeyRound : Save} disabled={ocupado}>
            {ocupado ? 'Guardando…' : titulo}
          </Button>
          <Button variant="secondary" icon={X} onClick={onCerrar} disabled={ocupado}>Cancelar</Button>
          {esAlta && !ocupado && (
            <Link to="/medicos" state={{ registrarMedico: true }}>Registrar médico</Link>
          )}
        </div>
      </form>
    </section>
  )
}

export default UsuarioForm
