import { useEffect, useRef } from 'react'
import { ArrowLeft, ShieldLock } from 'lucide-react'
import { useNavigate } from 'react-router-dom'
import Button from '../components/Button'
import './AccesoDenegado.css'

function AccesoDenegado() {
  const navigate = useNavigate()
  const tituloRef = useRef(null)

  useEffect(() => {
    tituloRef.current?.focus()
  }, [])

  return (
    <section className="acceso-denegado" aria-labelledby="titulo-acceso-denegado">
      <div className="acceso-denegado__icono">
        <ShieldLock size={32} aria-hidden="true" />
      </div>
      <p className="acceso-denegado__codigo">403</p>
      <h2 id="titulo-acceso-denegado" ref={tituloRef} tabIndex={-1}>Acceso denegado</h2>
      <p>No tienes los permisos necesarios para acceder a esta sección del sistema.</p>
      <p className="acceso-denegado__ayuda">Si consideras que deberías tener acceso, comunícate con el administrador.</p>
      <Button icon={ArrowLeft} onClick={() => navigate('/', { replace: true })}>
        Volver al dashboard
      </Button>
    </section>
  )
}

export default AccesoDenegado
