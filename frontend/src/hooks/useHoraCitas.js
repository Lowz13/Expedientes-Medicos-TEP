import { useEffect, useState } from 'react'
import { intervaloCita } from '../utils/estadoCita'

export default function useHoraCitas(citas) {
  const [ahora, setAhora] = useState(() => Date.now())

  useEffect(() => {
    let siguiente = Infinity
    for (const cita of citas) {
      if (cita.estado !== 'PROGRAMADA') continue
      const intervalo = intervaloCita(cita)
      if (!intervalo) continue
      if (intervalo.inicio > ahora) siguiente = Math.min(siguiente, intervalo.inicio)
      if (intervalo.fin > ahora) siguiente = Math.min(siguiente, intervalo.fin)
    }

    function actualizar() {
      setAhora(Date.now())
    }

    const temporizador = Number.isFinite(siguiente)
      ? window.setTimeout(actualizar, Math.min(2_147_483_647, Math.max(0, siguiente - Date.now())))
      : null
    window.addEventListener('focus', actualizar)
    document.addEventListener('visibilitychange', actualizar)
    return () => {
      if (temporizador !== null) window.clearTimeout(temporizador)
      window.removeEventListener('focus', actualizar)
      document.removeEventListener('visibilitychange', actualizar)
    }
  }, [citas, ahora])

  return ahora
}
