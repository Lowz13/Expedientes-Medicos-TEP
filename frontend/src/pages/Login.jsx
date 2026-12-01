import { useState } from 'react'
import Input from '../components/Input'
import Button from '../components/Button'
import { iniciarSesion } from '../services/authService'
import './Login.css'
import { useAuth } from '../auth/useAuth'
import { useNavigate } from 'react-router-dom'

function Login() {
  const [identificador, setIdentificador] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [cargando, setCargando] = useState(false)
  const { iniciarSesionLocal } = useAuth()
  const navigate = useNavigate()

  async function handleSubmit(event) {
    event.preventDefault()

    setError('')
    setCargando(true)

    try {
      const datos = await iniciarSesion(identificador, password)

      const sesionValida = iniciarSesionLocal(datos)

      if(!sesionValida) {
        setPassword('')
        setError('La sesión recibida no es válida o ha vencido.')
        return
      }

      navigate('/', { replace: true })
    } catch (error) {
      setPassword('')
      const estado = error.response?.status

      if (estado === 401) {
        setError('Usuario o contraseña incorrectos.')
      } else if (estado === 403) {
        setError('Tu cuenta está desactivada o no tienes permiso para ingresar.')
      } else if (!error.response) {
        setError('No se pudo conectar con el servidor. Inténtalo más tarde.')
      } else {
        setError('Ocurrió un error al iniciar sesión. Inténtalo nuevamente.')
      }
    } finally {
      setCargando(false)
    }
  }

  return (
    <div className="medisync-login">
      <section className="medisync-login__brand">
        <h1>MediSync</h1>
        <p>Sistema de gestión clínica</p>
      </section>

      <section className="medisync-login__content">
        <form
          className="medisync-login__form"
          onSubmit={handleSubmit}
        >
          <h2>Iniciar sesión</h2>

          <p>Ingresa tus credenciales para acceder al sistema.</p>

          <Input
            id="identificador"
            name="identifier"
            label="Usuario o correo electrónico"
            type="text"
            placeholder="Ingresa tu usuario o correo electrónico"
            value={identificador}
            onChange={(event) => setIdentificador(event.target.value)}
            required
          />

          <Input
            id="password"
            name="password"
            label="Contraseña"
            type="password"
            placeholder="Ingresa tu contraseña"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            required
          />

          {error && (
            <p className="medisync-login__error" role="alert">
              {error}
            </p>
          )}

          <Button type="submit" disabled={cargando}>
            {cargando ? 'Iniciando sesión...' : 'Iniciar sesión'}
          </Button>
        </form>
      </section>
    </div>
  )
}

export default Login