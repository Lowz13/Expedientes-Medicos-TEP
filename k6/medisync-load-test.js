import http from 'k6/http';
import { check, sleep, fail } from 'k6';

// ==========================================
// CONFIGURACIÓN DEL SERVIDOR
// ==========================================

const BASE_URL = (
    __ENV.BASE_URL || 'http://localhost:8080/api'
).replace(/\/+$/, '');

const remoto = !/^http:\/\/(localhost|127\.0\.0\.1)(:\d+)?\/api$/.test(BASE_URL);

if (remoto && __ENV.AUTORIZAR_REMOTO !== 'si') {
    throw new Error(
        'Se requiere autorización para realizar pruebas de carga remotas.'
    );
}

// ==========================================
// RUTAS Y USUARIOS
// ==========================================

const rutasMedico = [
    '/pacientes',
    '/citas'
];

const usuarios = {
    admin: {
        token: __ENV.TOKEN_ADMIN,
        rutas: [
            '/pacientes',
            '/medicos',
            '/citas',
            '/usuarios'
        ]
    },

    recepcion: {
        token: __ENV.TOKEN_RECEPCION,
        rutas: [
            '/pacientes',
            '/medicos',
            '/citas'
        ]
    },

    medico1: {
        token: __ENV.TOKEN_MEDICO_1,
        rutas: rutasMedico
    },

    medico2: {
        token: __ENV.TOKEN_MEDICO_2,
        rutas: rutasMedico
    },

    medico3: {
        token: __ENV.TOKEN_MEDICO_3,
        rutas: rutasMedico
    },

    medico4: {
        token: __ENV.TOKEN_MEDICO_4,
        rutas: rutasMedico
    }
};

// ==========================================
// ESCENARIOS DE CARGA
// ==========================================

const scenarios = {};

for (const usuario of Object.keys(usuarios)) {
    scenarios[usuario] = {
        executor: 'constant-vus',
        vus: 1,
        duration: '1m',
        gracefulStop: '10s',
        exec: usuario
    };
}

// ==========================================
// CRITERIOS DE EVALUACIÓN
// ==========================================

export const options = {
    scenarios,

    discardResponseBodies: true,

    thresholds: {
        checks: [
            'rate==1'
        ],

        http_req_failed: [
            {
                threshold: 'rate<0.01',
                abortOnFail: true,
                delayAbortEval: '10s'
            }
        ],

        http_req_duration: [
            'p(95)<500'
        ]
    }
};

// ==========================================
// VALIDACIÓN INICIAL DE TOKENS
// ==========================================

export function setup() {
    const tokens = [];

    for (const [usuario, datos] of Object.entries(usuarios)) {

        if (!datos.token || datos.token.startsWith('Bearer ')) {
            fail('Falta un JWT válido para: ' + usuario);
        }

        tokens.push(datos.token);
    }

    if (new Set(tokens).size !== tokens.length) {
        fail('Existen tokens duplicados entre los usuarios.');
    }

    console.log('Seis tokens cargados correctamente.');
    console.log('Iniciando prueba de carga de 60 segundos.');
}

// ==========================================
// EJECUCIÓN DE PETICIONES HTTP
// ==========================================

function ejecutarPrueba(usuario) {

    const datos = usuarios[usuario];

    for (const ruta of datos.rutas) {

        const respuesta = http.get(BASE_URL + ruta, {

            headers: {
                Authorization: 'Bearer ' + datos.token,
                Accept: 'application/json'
            },

            tags: {
                name: 'GET ' + ruta,
                usuario: usuario
            },

            redirects: 0,
            timeout: '10s'
        });

        const correcto = check(respuesta, {
            [`${usuario}: GET ${ruta} - HTTP 200`]:
                (r) => r.status === 200
        });

        if (!correcto) {

            console.warn(
                usuario + ' GET ' + ruta +
                ': HTTP ' + respuesta.status
            );

            sleep(1);
            return;
        }

        // Simula una pausa entre acciones del usuario.
        sleep(1);
    }
}

// ==========================================
// FUNCIONES POR USUARIO
// ==========================================

export function admin() {
    ejecutarPrueba('admin');
}

export function recepcion() {
    ejecutarPrueba('recepcion');
}

export function medico1() {
    ejecutarPrueba('medico1');
}

export function medico2() {
    ejecutarPrueba('medico2');
}

export function medico3() {
    ejecutarPrueba('medico3');
}

export function medico4() {
    ejecutarPrueba('medico4');
}