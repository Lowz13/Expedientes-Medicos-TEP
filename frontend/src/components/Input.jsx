import { useState } from 'react'
import { Eye, EyeOff } from 'lucide-react'
import './Input.css'

function Input({
  id,
  label,
  type = 'text',
  name,
  value,
  onChange,
  placeholder,
  autoComplete,
  min,
  required = false,
  disabled = false,
  error,
  icon: Icon,
}) {
  const [mostrarPassword, setMostrarPassword] = useState(false)

  const esPassword = type === 'password'

  const tipoInput =
    esPassword && mostrarPassword ? 'text' : type

  // Evita duplicar asteriscos en etiquetas existentes.
  const etiquetaLimpia = label?.replace(/\s*\*\s*$/, '')

  return (
    <div className="medisync-input-group">
      <label
        htmlFor={id}
        className="medisync-input-label"
      >
        {Icon && (
          <Icon
            size={16}
            className="medisync-input-label-icon"
            aria-hidden="true"
          />
        )}

        <span>
        {etiquetaLimpia}
        {required && (
          <span
            className="medisync-input-required"
            aria-hidden="true"
          >
            {' '}*
          </span>
        )}
        </span>
      </label>

      <div className="medisync-input-wrapper">
        <input
          id={id}
          name={name}
          type={tipoInput}
          onClick={(evento) => {
            if (
              (tipoInput === 'date' || tipoInput === 'datetime-local') &&
              !disabled
            ) {
              try {
                evento.currentTarget.showPicker?.()
              } catch {
                // Algunos navegadores no permiten abrirlo mediante código.
                // En ese caso, se mantiene el comportamiento nativo.
              }
            }
          }}
          value={value}
          onChange={onChange}
          placeholder={placeholder}
          autoComplete={autoComplete}
          min={min}
          required={required}
          disabled={disabled}
          aria-invalid={Boolean(error)}
          aria-required={required}
          aria-describedby={
            error ? `${id}-error` : undefined
          }
          className={`medisync-input ${
            esPassword ? 'medisync-input--password' : ''
          } ${
            error ? 'medisync-input--error' : ''
          }`}
        />

        {esPassword && (
          <button
            type="button"
            className="medisync-input-toggle"
            onClick={() =>
              setMostrarPassword((anterior) => !anterior)
            }
            disabled={disabled}
            aria-label={
              mostrarPassword
                ? 'Ocultar contraseña'
                : 'Mostrar contraseña'
            }
            aria-pressed={mostrarPassword}
            title={
              mostrarPassword
                ? 'Ocultar contraseña'
                : 'Mostrar contraseña'
            }
          >
            {mostrarPassword ? (
              <EyeOff size={18} aria-hidden="true" />
            ) : (
              <Eye size={18} aria-hidden="true" />
            )}
          </button>
        )}
      </div>

      {error && (
        <span
          id={`${id}-error`}
          className="medisync-input-error"
          role="alert"
        >
          {error}
        </span>
      )}
    </div>
  )
}

export default Input