import { useEffect, useState } from 'react'
import { obtenerDatosClinicosPaciente } from '../services/pacienteService'

export default function useDatosClinicosPaciente(id) {
  const [resultado, setResultado] = useState(null)

  useEffect(() => {
    if (!id) return

    const consulta = new AbortController()
    const { signal } = consulta
    void obtenerDatosClinicosPaciente(id, { signal }).then(
      (datos) => {
        if (!signal.aborted) setResultado({ id, datos })
      },
      (error) => {
        if (!signal.aborted) {
          const sinPermiso = [401, 403].includes(error.response?.status)
          setResultado({
            id,
            error: sinPermiso
              ? 'No tienes autorización para consultar la información clínica.'
              : 'No se pudo cargar la información clínica.',
          })
        }
      }
    )

    return () => consulta.abort()
  }, [id])

  const actual = resultado?.id === id ? resultado : null
  return {
    datos: actual?.datos,
    error: actual?.error,
    cargando: Boolean(id) && !actual,
  }
}
