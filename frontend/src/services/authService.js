import axios from 'axios';

const API_URL = `${import.meta.env.VITE_API_URL || 'http://localhost:8080/api'}/auth`

export async function iniciarSesion(identificador, password) {
    const respuesta = await axios.post(`${API_URL}/login`, {
        identificador,
        password,
    })

    return respuesta.data
}