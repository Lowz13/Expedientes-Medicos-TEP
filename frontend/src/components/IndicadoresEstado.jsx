import { UserRoundCheck, UserRoundMinus, UsersRound } from 'lucide-react'
import '../styles/gestionUsuarios.css'

function IndicadoresEstado({ registros, entidad }) {
  const activos = registros.filter((registro) => registro.activo).length
  const indicadores = [
    { etiqueta: `Total de ${entidad}`, cantidad: registros.length, Icono: UsersRound },
    { etiqueta: `${entidad} activos`, cantidad: activos, Icono: UserRoundCheck },
    { etiqueta: `${entidad} suspendidos`, cantidad: registros.length - activos, Icono: UserRoundMinus },
  ]

  return (
    <dl className="gestionar-usuarios-indicadores">
      {indicadores.map(({ etiqueta, cantidad, Icono }) => (
        <div key={etiqueta}>
          <dt><Icono size={18} aria-hidden="true" />{etiqueta}</dt>
          <dd>{cantidad}</dd>
        </div>
      ))}
    </dl>
  )
}

export default IndicadoresEstado
