
export function tokenExpirado(token) {
  if (!token || typeof token !== 'string') {
    return true
  }

  try {
    const partes = token.split('.')

    if (partes.length !== 3) {
      return true
    }

    const base64 = partes[1]
      .replace(/-/g, '+')
      .replace(/_/g, '/')

    const payload = JSON.parse(atob(base64))

    if (typeof payload.exp !== 'number') {
      return true
    }

    return Date.now() >= payload.exp * 1000
  } catch {
    return true
  }
}