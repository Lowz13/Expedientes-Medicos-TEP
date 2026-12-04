import { useState } from 'react'
import Input from './Input'
import Button from './Button'
import {UserRound,CalendarDays,Phone,Mail,Save,UserRoundPlus,X,NotebookPen} from 'lucide-react'

const camposIniciales = {
  nombre: '',
  apellidoPaterno: '',
  apellidoMaterno: '',
  fechaNacimiento: '',
  telefono: '',
  correo: '',
  alergias: '',
  antecedentes: '',
}

function fechaLocal() {
  const hoy = new Date()
  const anio = hoy.getFullYear()
  const mes = String(hoy.getMonth() + 1).padStart(2, '0')
  const dia = String(hoy.getDate()).padStart(2, '0')
  return `${anio}-${mes}-${dia}`
}

function PacienteForm({ paciente = null, onGuardar, onCancelar, guardando = false }) {
  const [formulario, setFormulario] = useState(() => ({
    ...camposIniciales,
    ...paciente,
  }))
  const [errores, setErrores] = useState({})

  const esEdicion = Boolean(paciente?.id)

  function actualizarCampo(evento) {
    const { name, value } = evento.target

    setFormulario((anterior) => ({
      ...anterior,
      [name]: value,
    }))

    setErrores((anteriores) => ({
      ...anteriores,
      [name]: '',
    }))
  }

  function validar(datos) {
    const nuevosErrores = {}

    for (const campo of [
      'nombre',
      'apellidoPaterno',
      'apellidoMaterno',
      'telefono',
    ]) {
      if (!datos[campo]) {
        nuevosErrores[campo] = 'Este campo es obligatorio.'
      }
    }

    if (!datos.fechaNacimiento) {
      nuevosErrores.fechaNacimiento = 'La fecha es obligatoria.'
    } else if (
      !/^\d{4}-\d{2}-\d{2}$/.test(datos.fechaNacimiento) ||
      Number.isNaN(Date.parse(`${datos.fechaNacimiento}T12:00:00`))
    ) {
      nuevosErrores.fechaNacimiento = 'Ingresa una fecha válida.'
    } else if (datos.fechaNacimiento >= fechaLocal()) {
      nuevosErrores.fechaNacimiento = 'La fecha debe ser anterior a hoy.'
    }

    if (
      datos.correo &&
      !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(datos.correo)
    ) {
      nuevosErrores.correo = 'Ingresa un correo electrónico válido.'
    }

    return nuevosErrores
  }

  function handleSubmit(evento) {
    evento.preventDefault()

    const datos = {
      nombre: formulario.nombre.trim(),
      apellidoPaterno: formulario.apellidoPaterno.trim(),
      apellidoMaterno: formulario.apellidoMaterno.trim(),
      fechaNacimiento: formulario.fechaNacimiento,
      telefono: formulario.telefono.trim(),
      correo: formulario.correo.trim(),
      alergias: formulario.alergias.trim(),
      antecedentes: formulario.antecedentes.trim(),
    }

    const nuevosErrores = validar(datos)
    setErrores(nuevosErrores)

    if (Object.keys(nuevosErrores).length > 0) {
      return
    }

    onGuardar(datos)
  }

  return (
    <section
      aria-label={esEdicion ? 'Editar paciente' : 'Registrar paciente'}
      style={{
        background: 'var(--color-surface)',
        border: '1px solid var(--color-border)',
        borderRadius: 'var(--radius-card)',
        padding: '24px',
        marginBottom: '24px',
      }}
    >

    <p
      style={{
        color: 'var(--color-muted)',
        fontSize: '13px',
        marginBottom: '16px',
      }}
    >
      Los campos marcados con * son obligatorios.
    </p>

      <h2 style={{ marginTop: 0 }}>
        {esEdicion ? 'Editar paciente' : 'Registrar paciente'}
      </h2>

      <form onSubmit={handleSubmit}>
        <div
          style={{
            display: 'grid',
            gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))',
            gap: '16px',
            marginBottom: '16px',
          }}
        >
          <Input
            id="paciente-nombre"
            name="nombre"
            label="Nombre"
            icon={UserRound}
            value={formulario.nombre}
            onChange={actualizarCampo}
            error={errores.nombre}
            required
          />

          <Input
            id="paciente-apellido-paterno"
            name="apellidoPaterno"
            label="Apellido paterno"
            icon={UserRound}
            value={formulario.apellidoPaterno}
            onChange={actualizarCampo}
            error={errores.apellidoPaterno}
            required
          />

          <Input
            id="paciente-apellido-materno"
            name="apellidoMaterno"
            label="Apellido materno"
            icon={UserRound}
            value={formulario.apellidoMaterno}
            onChange={actualizarCampo}
            error={errores.apellidoMaterno}
            required
          />

          <Input
            id="paciente-fecha"
            name="fechaNacimiento"
            type="date"
            label="Fecha de nacimiento"
            icon={CalendarDays}
            value={formulario.fechaNacimiento}
            onChange={actualizarCampo}
            error={errores.fechaNacimiento}
            required
          />

          <Input
            id="paciente-telefono"
            name="telefono"
            type="tel"
            label="Teléfono"
            icon={Phone}
            value={formulario.telefono}
            onChange={actualizarCampo}
            error={errores.telefono}
            required
          />

          <Input
            id="paciente-correo"
            name="correo"
            type="email"
            label="Correo electrónico"
            icon={Mail}
            value={formulario.correo}
            onChange={actualizarCampo}
            error={errores.correo}
          />
        </div>

        <div
          style={{
            display: 'grid',
            gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))',
            gap: '16px',
            marginBottom: '20px',
          }}
        >
          {[
            { name: 'alergias', label: 'Alergias'  },
            { name: 'antecedentes', label: 'Antecedentes' },
          ].map(({ name, label }) => (
            <div
              key={name}
              className="medisync-input-group"
            >
              <label
                className="medisync-input-label"
                htmlFor={`paciente-${name}`}
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  gap: '6px'
                }}
              >
                <NotebookPen size={16} aria-hidden="true" />
                {label}
              </label>
              <textarea
                id={`paciente-${name}`}
                name={name}
                value={formulario[name]}
                onChange={actualizarCampo}
                rows={3}
                className="medisync-input"
                style={{ resize: 'vertical' }}
              />
            </div>
          ))}
        </div>

        <div
          style={{
            display: 'flex',
            gap: '12px',
            justifyContent: 'flex-end',
            flexWrap: 'wrap',
          }}
        >
          <Button
            type="button"
            variant="secondary"
            icon={X}
            onClick={onCancelar}
            disabled={guardando}
          >
            Cancelar
          </Button>

          <Button
            type="submit"
            icon={esEdicion ? Save : UserRoundPlus}
            disabled={guardando}
          >
            {guardando
              ? 'Guardando...'
              : esEdicion
                ? 'Guardando...'
                : 'Registrar paciente'}
          </Button>
        </div>
      </form>
    </section>
  )
}

export default PacienteForm