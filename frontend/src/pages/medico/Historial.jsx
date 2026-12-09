import { useState, useEffect, useRef } from 'react'
import { useLocation } from 'react-router-dom'
import { Upload, Download, FileImage, FileText, Trash2, Search, UserRound, X, CheckCircle2, FileDown } from 'lucide-react'
import './Historial.css'
import { useAuth } from '../../auth/useAuth'
import Table from '../../components/Table'
import FichaClinicaPaciente from '../../components/FichaClinicaPaciente'
import { listarTodosPacientes } from '../../services/pacienteService'
import { getConsultas, descargarReportePdf } from '../../services/consultaService'
import { subirArchivo, obtenerArchivo, eliminarArchivo } from '../../services/archivoService'
import { formatearFechaHora } from '../../utils/formatoFecha'
import '../../styles/gestionEstados.css'

function obtenerNombreVisible(archivo) {
  const nombre = archivo.replace(
    /^[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}_/i,
    ''
  )

  if (/^[0-9a-f-]{36}\.(pdf|jpg|png)$/i.test(nombre)) {
    return `Archivo_${nombre.slice(0, 8)}.${nombre.split('.').pop()}`
  }

  return nombre
}

function normalizarTexto(texto) {
  return String(texto ?? '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .trim()
}

function nombreCompleto(paciente) {
  return [
    paciente.nombre,
    paciente.apellidoPaterno,
    paciente.apellidoMaterno,
  ].filter(Boolean).join(' ')
}

function Historial() {
  const [busquedaPaciente, setBusquedaPaciente] = useState('')
  const location = useLocation()
  const { sesion } = useAuth()

  const esMedico = sesion?.rol === 'MEDICO'
  const esAdmin = sesion?.rol === 'ADMIN'

  const [pacientes, setPacientes] = useState([])
  const [pacienteId, setPacienteId] = useState(
    location.state?.pacienteId || ''
  )

  const [citaVinculada, setCitaVinculada] = useState(location.state?.citaId || '')
  const [resultado, setResultado] = useState(null)
  const [cargando, setCargando] = useState(false)
  const [error, setError] = useState('')

  const [mensajeExito, setMensajeExito] = useState(
    location.state?.mensajeExito || ''
  )

  const [errorArchivo, setErrorArchivo] = useState('')
  const [procesando, setProcesando] = useState(false)

  // Estado para el botón de PDF
  const [descargandoPdf, setDescargandoPdf] = useState(null)

  const fileInputRef = useRef(null)
  const consultaRef = useRef(null)

  useEffect(() => {
    let activo = true

    const cargarPacientes = async () => {
      try {
        const data = await listarTodosPacientes()
        if (activo) setPacientes(data)
      } catch {
        if (activo) {
          setError('Error al cargar la lista de pacientes.')
        }
      }
    }

    cargarPacientes()

    return () => {
      activo = false
    }
  }, [])

  useEffect(() => {
    if (!pacienteId) return

    let activo = true

    const cargarHistorial = async () => {
      setCargando(true)
      setError('')

      try {
        const data = await getConsultas(pacienteId)

        if (activo) {
          setResultado({ pacienteId, data })
        }
      } catch (err) {
        if (activo) {
          if ([401, 403].includes(err.response?.status)) {
            setError('No tienes autorización para ver el historial clínico.')
          } else {
            setError('Error al cargar el historial. Revisa la conexión.')
          }
        }
      } finally {
        if (activo) setCargando(false)
      }
    }

    cargarHistorial()

    return () => {
      activo = false
    }
  }, [pacienteId])

  const handleCambiarPaciente = (id) => {
    if (procesando) return

    setResultado(null)
    setError('')
    setErrorArchivo('')
    setMensajeExito('')
    consultaRef.current = null
    setPacienteId(id)
    setCitaVinculada('')
    setBusquedaPaciente('')
  }

  const handleSubirClick = (consulta) => {
    if (!esMedico || procesando) return

    consultaRef.current = {
      consultaId: consulta.id,
      pacienteId: consulta.pacienteId,
    }

    setErrorArchivo('')
    setMensajeExito('')
    fileInputRef.current?.click()
  }

  const handleFileChange = async (event) => {
    const file = event.target.files?.[0]
    const consulta = consultaRef.current

    event.target.value = ''

    if (!file || !consulta || !esMedico || procesando) {
      return
    }

    setProcesando(true)
    setErrorArchivo('')

    try {
      const respuesta = await subirArchivo(
        file,
        consulta.consultaId,
        consulta.pacienteId
      )

      setResultado((anterior) => {
        if (anterior?.pacienteId !== consulta.pacienteId) {
          return anterior
        }

        return {
          ...anterior,
          data: anterior.data.map((item) =>
            item.id === consulta.consultaId
              ? {
                  ...item,
                  archivos: [
                    ...new Set([
                      ...(item.archivos || []),
                      respuesta.fileName,
                    ]),
                  ],
                }
              : item
          ),
        }
      })

      setMensajeExito('Archivo subido correctamente.')
    } catch (err) {
      setErrorArchivo(
        err.response?.data?.message ||
        err.response?.data?.error ||
        err.message ||
        'Error al subir el archivo.'
      )
    } finally {
      setProcesando(false)
      consultaRef.current = null
    }
  }

  const handleDescargar = async (fileName) => {
    if (procesando) return

    setProcesando(true)
    setErrorArchivo('')
    setMensajeExito('')

    let url

    try {
      const blob = await obtenerArchivo(fileName)

      url = URL.createObjectURL(blob)

      const enlace = document.createElement('a')
      enlace.href = url
      enlace.download = `MediSync_${obtenerNombreVisible(fileName)}`

      document.body.appendChild(enlace)
      enlace.click()
      enlace.remove()

      setMensajeExito('Archivo descargado correctamente.')
    } catch {
      setErrorArchivo('No se pudo descargar el archivo.')
    } finally {
      if (url) {
        setTimeout(() => URL.revokeObjectURL(url), 1000)
      }

      setProcesando(false)
    }
  }

  const handleEliminarArchivo = async (consulta, archivo) => {
    if (!esMedico || procesando) return

    const nombre = obtenerNombreVisible(archivo)

    const confirmado = window.confirm(
      `¿Deseas eliminar ${nombre}?\n\n` +
      'Esta acción no se podrá deshacer.'
    )

    if (!confirmado) return

    setProcesando(true)
    setErrorArchivo('')
    setMensajeExito('')

    try {
      await eliminarArchivo(consulta.id, archivo)

      setResultado((anterior) => {
        if (anterior?.pacienteId !== consulta.pacienteId) {
          return anterior
        }

        return {
          ...anterior,
          data: anterior.data.map((item) =>
            item.id === consulta.id
              ? {
                  ...item,
                  archivos: (item.archivos || []).filter(
                    (nombre) => nombre !== archivo
                  ),
                }
              : item
          ),
        }
      })

      setMensajeExito('Archivo eliminado correctamente.')
    } catch (err) {
      if (err.response?.status === 403) {
        setErrorArchivo('Solo puedes eliminar archivos de tus propias consultas.')
      } else {
        setErrorArchivo('No se pudo eliminar el archivo.')
      }
    } finally {
      setProcesando(false)
    }
  }

  const handleDescargarPdf = async (consultaId) => {
    // 1. Evitar descargas simultáneas si alguna está en proceso
    if (descargandoPdf !== null) return

    setDescargandoPdf(consultaId)

    // 2. Limpiar mensajes anteriores
    setErrorArchivo('')
    setMensajeExito('')

    let url

    try {
      const blob = await descargarReportePdf(consultaId)
      url = URL.createObjectURL(blob)

      const enlace = document.createElement('a')
      enlace.href = url
      enlace.download = `MediSync_Reporte_Consulta_${consultaId}.pdf`
      document.body.appendChild(enlace)
      enlace.click()
      enlace.remove()

      setMensajeExito('Reporte PDF descargado correctamente.')
    } catch (err) {
      // 3. Usar setErrorArchivo en lugar de setError
      if (err.response?.status === 401 || err.response?.status === 403) {
        setErrorArchivo('No tienes autorización para descargar este reporte.')
      } else {
        setErrorArchivo('Error al descargar el reporte PDF.')
      }
    } finally {
      if (url) {
        setTimeout(() => URL.revokeObjectURL(url), 1000)
      }
      setDescargandoPdf(null)
    }
  }

  const pacienteSeleccionado = pacientes.find(
    (p) => p.id === pacienteId
  )

  const palabrasBusqueda = normalizarTexto(busquedaPaciente)
    .split(/\s+/)
    .filter(Boolean)

  const pacientesFiltrados = palabrasBusqueda.length
    ? pacientes.filter((paciente) => {
        const texto = normalizarTexto(
          `${nombreCompleto(paciente)} ${paciente.id}`
        )

        return palabrasBusqueda.every(
          (palabra) => texto.includes(palabra)
        )
      })
    : []

  const columnas = [
    {
      key: 'fechaConsulta',
      label: 'Fecha y hora',
      render: (_, item) =>
        formatearFechaHora(item.fechaConsulta),
    },
    {
      key: 'medicoId',
      label: 'Médico',
      render: (_, item) =>
        item.medicoNombre || `ID: ${item.medicoId}`,
    },
    { key: 'diagnostico', label: 'Diagnóstico' },
    { key: 'tratamiento', label: 'Tratamiento' },
    { key: 'notasMedicas', label: 'Notas médicas' },
    {
      key: 'archivos',
      label: 'Archivos clínicos',
      render: (_, consulta) => (
        <div className="archivos-clinicos">
          {esMedico && (
            <button
              type="button"
              className="archivo-subir"
              disabled={procesando}
              onClick={() => handleSubirClick(consulta)}
            >
              <Upload size={16} />
              Adjuntar archivo
            </button>
          )}

          {(consulta.archivos || []).map((archivo) => {
            const nombre = obtenerNombreVisible(archivo)
            const extension = archivo.split('.').pop().toUpperCase()
            const esPdf = extension === 'PDF'
            const Icono = esPdf ? FileText : FileImage

            return (
              <div key={archivo} className="archivo-item">
                <div className={`archivo-icono ${esPdf ? 'pdf' : 'imagen'}`}>
                  <Icono size={20} />
                </div>

                <div className="archivo-informacion">
                  <span className="archivo-nombre" title={nombre}>
                    {nombre}
                  </span>

                  <span className="archivo-tipo">
                    {esPdf ? 'Documento' : 'Imagen'} {extension}
                  </span>
                </div>

                <button
                  type="button"
                  className="archivo-descargar"
                  disabled={procesando}
                  onClick={() => handleDescargar(archivo)}
                  title={`Descargar ${nombre}`}
                  aria-label={`Descargar ${nombre}`}
                >
                  <Download size={18} />
                </button>

                {esMedico && sesion?.medicoId === consulta.medicoId && (
                  <button
                    type="button"
                     className="archivo-eliminar"
                     disabled={procesando}
                     onClick={() => handleEliminarArchivo(consulta, archivo)}
                     title={`Eliminar ${nombre}`}
                     aria-label={`Eliminar ${nombre}`}
                  >
                     <Trash2 size={18} />
                  </button>
                )}
              </div>
            )
          })}

          {!consulta.archivos?.length && (
            <span className="archivo-vacio">
              Sin archivos adjuntos
            </span>
          )}
        </div>
      ),
    },
    {
      key: 'reporte',
      label: 'Reporte',
      render: (_, consulta) => {
        if (!esMedico && !esAdmin) return null;

        const isDownloading = descargandoPdf === consulta.id;
        return (
          <button
            type="button"
            className="archivo-subir"
            disabled={descargandoPdf !== null} // Deshabilita si hay cualquier descarga activa
            onClick={() => handleDescargarPdf(consulta.id)}
            title="Descargar reporte PDF"
          >
            <FileDown size={16} />
            {isDownloading ? 'Descargando...' : 'Reporte PDF'}
          </button>
        )
      }
    }
  ]

  return (
    <>
      <div style={{ marginBottom: '1rem' }}>
        <h2>Historial clínico</h2>
      </div>

      {esMedico && (
        <input
          ref={fileInputRef}
          type="file"
          accept="image/jpeg,image/png,application/pdf"
          onChange={handleFileChange}
          style={{ display: 'none' }}
        />
      )}

      {mensajeExito && (
        <div
          style={{
            padding: '1rem',
            backgroundColor: '#d4edda',
            color: '#155724',
            borderRadius: '4px',
            marginBottom: '1rem',
          }}
        >
          {mensajeExito}
        </div>
      )}

      {errorArchivo && (
        <div
          style={{
            padding: '1rem',
            backgroundColor: '#f8d7da',
            color: '#721c24',
            borderRadius: '4px',
            marginBottom: '1rem',
          }}
        >
          {errorArchivo}
        </div>
      )}

      {procesando && <p>Procesando archivo...</p>}

      <div style={{ marginBottom: '1.5rem', maxWidth: '400px' }}>
        <label
          htmlFor="pacienteHistorial"
          style={{
            display: 'block',
            marginBottom: '0.5rem',
            fontWeight: 'bold',
          }}
        >
          Selecciona un paciente:
        </label>

        <div className="buscador-pacientes">
          <label htmlFor="buscarPaciente">
            Buscar paciente
          </label>

          {pacienteSeleccionado ? (
            <div className="paciente-seleccionado">
              <div className="paciente-avatar">
                <CheckCircle2 size={22} />
              </div>

              <div className="paciente-datos">
                <strong>{nombreCompleto(pacienteSeleccionado)}</strong>

                <small>ID: {pacienteSeleccionado.id}</small>

                {!pacienteSeleccionado.activo && (
                  <span className="estado-registro suspendido">
                    Suspendido
                  </span>
                )}
              </div>

              <button
                type="button"
                className="paciente-limpiar"
                disabled={procesando}
                onClick={() => handleCambiarPaciente('')}
                title="Cambiar paciente"
                aria-label="Cambiar paciente"
              >
                <X size={20} />
              </button>
            </div>
          ) : (
            <>
              <div className="paciente-busqueda-input">
                <Search size={20} />

                <input
                  id="buscarPaciente"
                  type="search"
                  placeholder="Nombre completo o ID del paciente..."
                  value={busquedaPaciente}
                  disabled={procesando}
                  onChange={(e) =>
                    setBusquedaPaciente(e.target.value)
                  }
                  autoComplete="off"
                />
              </div>

              {busquedaPaciente.trim() && (
                <div className="paciente-resultados">
                  {pacientesFiltrados.length > 0 ? (
                    <>
                      <div className="paciente-resultados-total">
                        {pacientesFiltrados.length} pacientes encontrados
                      </div>

                      {pacientesFiltrados.slice(0, 20).map((p) => (
                        <button
                          key={p.id}
                          type="button"
                          className="paciente-resultado"
                          disabled={procesando}
                          onClick={() => handleCambiarPaciente(p.id)}
                        >
                          <div className="paciente-avatar">
                            <UserRound size={20} />
                          </div>

                          <div className="paciente-datos">
                            <strong>{nombreCompleto(p)}</strong>
                            <small>ID: {p.id}</small>
                          </div>
                        </button>
                      ))}

                      {pacientesFiltrados.length > 20 && (
                        <p className="paciente-resultados-total">
                          Escribe más caracteres para precisar la búsqueda.
                        </p>
                      )}
                    </>
                  ) : (
                    <p className="paciente-sin-resultados">
                      No se encontraron pacientes.
                    </p>
                  )}
                </div>
              )}
            </>
          )}
        </div>
      </div>

      {pacienteSeleccionado && (
        <FichaClinicaPaciente key={pacienteSeleccionado.id} paciente={pacienteSeleccionado} />
      )}

      {error && (
        <p style={{ color: 'var(--color-error)' }}>{error}</p>
      )}

      {!pacienteId ? (
        <p>Selecciona un paciente para cargar su historial clínico.</p>
      ) : error ? null : cargando ||
        resultado?.pacienteId !== pacienteId ? (
        <p>Cargando historial...</p>
      ) : (
        <>
          {citaVinculada && (
            <button type="button" className="medisync-button medisync-button--secondary"
              onClick={() => setCitaVinculada('')}>Ver historial completo</button>
          )}
          <Table
            columns={columnas}
            data={citaVinculada ? resultado.data.filter((consulta) => consulta.citaId === citaVinculada) : resultado.data}
            emptyMessage={citaVinculada ? 'No se encontró la consulta vinculada a esta cita.'
              : 'Este paciente no tiene consultas registradas.'}
          />
        </>
      )}
    </>
  )
}

export default Historial