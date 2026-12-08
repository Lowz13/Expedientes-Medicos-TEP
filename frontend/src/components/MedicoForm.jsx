import { useState } from 'react'
import Input from './Input'
import HorariosMedico from './HorariosMedico'
import { diasLaborales, validarIntervalos } from '../utils/horariosLaborales'
import { fechaLocal } from '../utils/formatoFecha'
import Button from './Button'
import {UserRound,CalendarDays,Phone,Stethoscope,IdCard,AtSign,Mail,LockKeyhole,Save,X,UserRoundPlus} from 'lucide-react'

const camposIniciales = {
  nombre: '',
  apellidoPaterno: '',
  apellidoMaterno: '',
  fechaNacimiento: '',
  telefono: '',
  especialidad: '',
  cedulaProfesional: '',
  username: '',
  correo: '',
  password: '',
  horariosLaborales: [],
}

function MedicoForm({ medico = null, onGuardar, onCancelar, guardando = false }) {
  const esEdicion = Boolean(medico?.id)

  const [formulario, setFormulario] = useState(() => ({
    ...camposIniciales,
    ...medico,
    password: '',
    horariosLaborales: medico?.horariosLaborales ?? [],
  }))

  const [errores, setErrores] = useState({})
  const [horariosModificados, setHorariosModificados] = useState(false)

  function cambiarIntervalosDeDia(dia, intervalos) {
    setHorariosModificados(true)
    setFormulario((anterior) => ({
      ...anterior,
      horariosLaborales: [
        ...anterior.horariosLaborales.filter((horario) => horario.dia !== dia),
        ...intervalos,
      ],
    }))
  }

  function actualizarCampo(evento) {
    const { name, value } = evento.target

    setFormulario((anterior) => ({
      ...anterior,
      [name]: value,
    }))

    setErrores((anterior) => ({
      ...anterior,
      [name]: '',
    }))
  }

  function validar(datos) {
    const nuevosErrores = {}

    const obligatorios = [
      'nombre',
      'apellidoPaterno',
      'telefono',
      'especialidad',
      'cedulaProfesional',
      'username',
      'correo',
    ]

    for (const campo of obligatorios) {
      if (!datos[campo]) {
        nuevosErrores[campo] = 'Este campo es obligatorio.'
      }
    }

    if (
      datos.fechaNacimiento &&
      datos.fechaNacimiento >= fechaLocal()
    ) {
      nuevosErrores.fechaNacimiento =
        'La fecha debe ser anterior a hoy.'
    }

    if (
      datos.username &&
      (datos.username.length < 4 ||
        datos.username.length > 30 ||
        !/^[a-zA-Z0-9._]+$/.test(datos.username))
    ) {
      nuevosErrores.username =
        'Utiliza entre 4 y 30 caracteres: letras, números, puntos o guiones bajos.'
    }

    if (
      datos.correo &&
      !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(datos.correo)
    ) {
      nuevosErrores.correo =
        'Ingresa un correo electrónico válido.'
    }

    if (!esEdicion && !datos.password) {
      nuevosErrores.password =
        'La contraseña inicial es obligatoria.'
    } else if (
      datos.password &&
      datos.password.length < 8
    ) {
      nuevosErrores.password =
        'La contraseña debe tener al menos 8 caracteres.'
    }

    return nuevosErrores
  }

  function handleSubmit(evento) {
    evento.preventDefault()

    const datos = {
      nombre: formulario.nombre.trim(),
      apellidoPaterno: formulario.apellidoPaterno.trim(),
      apellidoMaterno: formulario.apellidoMaterno.trim(),
      fechaNacimiento: formulario.fechaNacimiento || null,
      telefono: formulario.telefono.trim(),
      especialidad: formulario.especialidad.trim(),
      cedulaProfesional: formulario.cedulaProfesional.trim(),
      username: formulario.username.trim(),
      correo: formulario.correo.trim(),
      ...(!esEdicion || horariosModificados ? { horariosLaborales: formulario.horariosLaborales } : {}),
      password: formulario.password,
    }

    const nuevosErrores = validar(datos)
    setErrores(nuevosErrores)

    const horariosInvalidos = diasLaborales.some(([dia]) =>
      validarIntervalos(formulario.horariosLaborales.filter((intervalo) => intervalo.dia === dia))
    )
    if (Object.keys(nuevosErrores).length > 0 || horariosInvalidos) {
      return
    }

    onGuardar(datos)
  }

  const campos = [
    {
      name: 'nombre',
      label: 'Nombre',
      icon: UserRound,
      required: true,
    },
    {
      name: 'apellidoPaterno',
      label: 'Apellido paterno',
      icon: UserRound,
      required: true,
    },
    {
      name: 'apellidoMaterno',
      label: 'Apellido materno',
      icon: UserRound,
    },
    {
      name: 'fechaNacimiento',
      label: 'Fecha de nacimiento',
      type: 'date',
      icon: CalendarDays,
    },
    {
      name: 'telefono',
      label: 'Teléfono',
      type: 'tel',
      icon: Phone,
      required: true,
    },
    {
      name: 'especialidad',
      label: 'Especialidad',
      icon: Stethoscope,
      required: true,
    },
    {
      name: 'cedulaProfesional',
      label: 'Cédula profesional',
      icon: IdCard,
      required: true,
    },
    {
      name: 'username',
      label: 'Nombre de usuario',
      icon: AtSign,
      required: true,
    },
    {
      name: 'correo',
      label: 'Correo electrónico',
      type: 'email',
      icon: Mail,
      required: true,
    },
    {
      name: 'password',
      label: esEdicion
        ? 'Nueva contraseña (opcional)'
        : 'Contraseña inicial',
      type: 'password',
      icon: LockKeyhole,
      required: !esEdicion,
    },
  ]

  return (
    <section
      aria-label={esEdicion ? 'Editar médico' : 'Registrar médico'}
      style={{
        padding: '24px',
        marginBottom: '24px',
        border: '1px solid var(--color-border)',
        borderRadius: 'var(--radius-card)',
        background: 'var(--color-surface)',
      }}
    >
      <h2 style={{ marginTop: 0 }}>
        {esEdicion ? 'Editar médico' : 'Registrar médico'}
      </h2>

      <p
        style={{
          color: 'var(--color-muted)',
          fontSize: '13px',
          marginBottom: '20px',
        }}
      >
        Los campos marcados con * son obligatorios.
      </p>

      <form onSubmit={handleSubmit}>
        <div
          style={{
            display: 'grid',
            gridTemplateColumns:
              'repeat(auto-fit, minmax(220px, 1fr))',
            gap: '16px',
            marginBottom: '16px',
          }}
        >
          {campos.map((campo) => (
            <Input
              key={campo.name}
              id={`medico-${campo.name}`}
              name={campo.name}
              label={campo.label}
              icon={campo.icon}
              type={campo.type || 'text'}
              value={formulario[campo.name]}
              onChange={actualizarCampo}
              error={errores[campo.name]}
              required={Boolean(campo.required)}
            />
          ))}
        </div>

        <HorariosMedico
          horarios={formulario.horariosLaborales}
          horariosAnteriores={medico?.horariosLaborales?.length ? [] : medico?.horarios ?? []}
          onCambiarDia={cambiarIntervalosDeDia}
          disabled={guardando}
        />

        <div
          style={{
            display: 'flex',
            justifyContent: 'flex-end',
            flexWrap: 'wrap',
            gap: '12px',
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
                ? 'Guardar cambios'
                : 'Registrar médico'}
          </Button>
        </div>
      </form>
    </section>
  )
}

export default MedicoForm