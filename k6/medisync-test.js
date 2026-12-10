import http from 'k6/http';
import { check, sleep, fail } from 'k6';

const BASE_URL = (
    __ENV.BASE_URL || 'http://localhost:8080/api'
).replace(/\/+$/, '');

const modo = __ENV.MODO || 'smoke';
const remoto = !/^http:\/\/(localhost|127\.0\.0\.1)(:\d+)?\/api$/.test(BASE_URL);

const roles = {
    admin: {
        token: __ENV.TOKEN_ADMIN,
        rutas: ['/pacientes', '/medicos', '/citas', '/usuarios']
    },
    recepcion: {
        token: __ENV.TOKEN_RECEPCION,
        rutas: ['/pacientes', '/medicos', '/citas']
    },
    medico: {
        token: __ENV.TOKEN_MEDICO,
        rutas: ['/pacientes', '/citas']
    }
};

if (__ENV.PACIENTE_ID) {
    const ruta = '/consultas/paciente/' +
        encodeURIComponent(__ENV.PACIENTE_ID);

    roles.admin.rutas.push(ruta);
    roles.medico.rutas.push(ruta);
}

if (!['smoke', 'carga'].includes(modo)) {
    throw new Error('Modo de prueba no válido.');
}

if (remoto && __ENV.AUTORIZAR_REMOTO !== 'si') {
    throw new Error('Se requiere autorización para probar el servidor remoto.');
}

if (remoto && modo === 'carga') {
    throw new Error('Las pruebas de carga están limitadas al entorno local.');
}

const scenarios = {};

for (const rol of Object.keys(roles)) {
    scenarios[rol] = modo === 'smoke'
        ? {
            executor: 'per-vu-iterations',
            vus: 1,
            iterations: 1,
            maxDuration: '1m',
            exec: rol
        }
        : {
            executor: 'ramping-vus',
            startVUs: 0,
            stages: [
                { duration: '10s', target: 1 },
                { duration: '20s', target: 3 },
                { duration: '10s', target: 0 }
            ],
            gracefulRampDown: '10s',
            exec: rol
        };
}

export const options = {
    scenarios,
    discardResponseBodies: true,
    thresholds: {
        http_req_failed: ['rate<0.01'],
        http_req_duration: ['p(95)<500'],
        checks: ['rate==1']
    }
};

export function setup() {
    for (const [rol, datos] of Object.entries(roles)) {
        if (!datos.token || datos.token.startsWith('Bearer ')) {
            fail('Falta el JWT válido del rol: ' + rol);
        }
    }
}

function ejecutarPrueba(rol) {
    const datos = roles[rol];

    for (const ruta of datos.rutas) {
        const nombre = ruta.startsWith('/consultas/paciente/')
            ? '/consultas/paciente/:id'
            : ruta;

        const respuesta = http.get(BASE_URL + ruta, {
            headers: {
                Authorization: 'Bearer ' + datos.token,
                Accept: 'application/json'
            },
            tags: {
                name: 'GET ' + nombre,
                rol: rol
            },
            redirects: 0,
            timeout: '10s'
        });

        const correcto = check(respuesta, {
            'Respuesta HTTP 200': (r) => r.status === 200
        });

        if (!correcto) {
            console.warn(
                rol + ' GET ' + nombre + ': HTTP ' + respuesta.status
            );
            return;
        }

        sleep(1);
    }
}

export function admin() {
    ejecutarPrueba('admin');
}

export function recepcion() {
    ejecutarPrueba('recepcion');
}

export function medico() {
    ejecutarPrueba('medico');
}