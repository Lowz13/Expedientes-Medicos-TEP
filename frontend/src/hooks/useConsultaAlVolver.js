import { useCallback, useEffect, useRef, useState } from 'react'

export default function useConsultaAlVolver(consultar) {
  const vistaRef = useRef(null)
  const [estado, setEstado] = useState(null)
  const estadoActual = estado?.consultar === consultar ? estado : null

  const ejecutarConsulta = useCallback((vista) => {
    const consulta = new AbortController()
    vista.consulta = consulta

    void consultar(consulta.signal).then(
      (datos) => {
        if (consulta.signal.aborted) return
        setEstado({ consultar, datos, error: null, cargando: false })
      },
      (error) => {
        if (consulta.signal.aborted) return
        setEstado((anterior) => ({
          consultar,
          datos: anterior?.consultar === consultar ? anterior.datos : null,
          error,
          cargando: false,
        }))
      }
    ).finally(() => {
      if (vista.consulta !== consulta) return
      vista.consulta = null
      consulta.abort()
    })
  }, [consultar])

  const recargar = useCallback((reiniciar = false) => {
    const vista = vistaRef.current
    if (!vista || (vista.consulta && !reiniciar)) return

    vista.consulta?.abort()
    setEstado((anterior) => ({
      consultar,
      datos: anterior?.consultar === consultar ? anterior.datos : null,
      error: null,
      cargando: true,
    }))
    ejecutarConsulta(vista)
  }, [consultar, ejecutarConsulta])

  useEffect(() => {
    const vista = { ciclo: new AbortController(), consulta: null }
    vistaRef.current = vista

    function actualizarAlEnfocar() {
      if (!document.hidden) recargar()
    }

    ejecutarConsulta(vista)
    window.addEventListener('focus', actualizarAlEnfocar)

    return () => {
      vistaRef.current = null
      vista.ciclo.abort()
      vista.consulta?.abort()
      window.removeEventListener('focus', actualizarAlEnfocar)
    }
  }, [ejecutarConsulta, recargar])

  function obtenerSignalDeVista() {
    return vistaRef.current?.ciclo.signal
  }

  return {
    datos: estadoActual?.datos ?? null,
    error: estadoActual?.error ?? null,
    cargando: estadoActual?.cargando ?? true,
    recargar,
    obtenerSignalDeVista,
  }
}
