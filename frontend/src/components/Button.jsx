import './Button.css'

function Button({
  children,
  type = 'button',
  variant = 'primary',
  disabled = false,
  onClick,
  icon: Icon,
}) {
  return (
    <button
      type={type}
      className={`medisync-button medisync-button--${variant}`}
      disabled={disabled}
      onClick={onClick}
    >
      {Icon && (
        <Icon
          size={18}
          aria-hidden="true"
          className="medisync-button-icon"
        />
      )}

      {children}
    </button>
  )
}

export default Button