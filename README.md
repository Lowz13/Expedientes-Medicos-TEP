# MediSync — Sistema de Gestión Clínica

MediSync es una aplicación web académica para organizar la atención en una clínica. El personal autorizado administra pacientes, médicos, horarios y citas, registra consultas, consulta expedientes y genera reportes PDF. Los pacientes se registran en el sistema y reciben avisos por correo. No tienen cuentas de acceso.

El proyecto fue organizado por un equipo de cuatro integrantes, con dos frentes de backend y dos de frontend. La [guía del equipo](docs/GUIA_EQUIPO.md) registra el reparto de responsabilidades y la fecha de entrega prevista del 1 de diciembre de 2026. La [documentación de diseño](docs/DISENO.md) recoge la identidad visual de MediSync, basada en el diseño A de Google Stitch.

## Funcionalidades

| Módulo | Alcance implementado |
|---|---|
| Autenticación y seguridad | Inicio y cierre de sesión, JWT, rutas protegidas en React y autorización de endpoints en Spring Security. La suspensión y el restablecimiento de contraseña invalidan los JWT anteriores. Una ruta conocida pero restringida muestra **403**. Una ruta inexistente muestra **404**. |
| Usuarios | ADMIN consulta, registra y edita cuentas, busca por ID, nombre, usuario o correo, filtra por rol y estado, restablece contraseñas y suspende o reactiva. Se impiden la autosuspensión y la suspensión del último administrador activo. Las altas de médicos se gestionan desde su propio módulo. |
| Pacientes | Registro, consulta y actualización de datos básicos. La sección administrativa permite buscar por nombre o ID y muestra indicadores de pacientes totales, activos y suspendidos. Solo ADMIN puede suspender o reactivar. Los historiales se conservan y los valores clínicos se consultan por una ruta separada. |
| Médicos | Registro, consulta y actualización de perfiles con especialidad, cédula y cuenta vinculada. ADMIN configura jornadas semanales con varios intervalos por día. La suspensión y reactivación sincronizan el perfil y su cuenta. |
| Citas y agenda | Programación, disponibilidad y cancelación. Se validan el horario laboral y los traslapes de médico y paciente para citas de 15, 30, 45 o 60 minutos. El médico consulta su agenda individual. La suspensión de un médico o paciente cancela las citas futuras programadas que le corresponden. |
| Consultas e historial | El médico registra consultas independientes o vinculadas a una cita desde Agenda, con diagnóstico, tratamiento y notas. El historial identifica al médico por su nombre completo y permite consultar expedientes de pacientes activos y suspendidos. La ficha clínica muestra alergias y antecedentes en las pantallas autorizadas. |
| Archivos clínicos | Carga y descarga de adjuntos vinculados a consultas, con visualización del nombre original. Se admiten **PDF, JPEG y PNG** validados por encabezado binario, con un límite de **5 MiB por archivo** y **6 MiB por solicitud multipart** configurados en Spring Boot. Solo el médico autor de la consulta puede eliminar sus adjuntos. |
| Reportes PDF | OpenPDF genera un reporte por consulta con identificación del paciente y del médico, fecha y hora, diagnóstico, tratamiento y notas médicas. El documento incorpora la identidad visual de MediSync y numeración de páginas. ADMIN y MEDICO pueden descargarlo. |
| Correo | Confirmaciones y avisos de cancelación manual o por suspensión mediante Gmail SMTP. Cada aviso se dirige al correo registrado del paciente y tiene plantillas HTML y de texto plano. Incluye los datos de identificación de la cita, fecha, horario y duración. La cancelación usa un motivo genérico. |

Los binarios se guardan en el directorio local `backend/uploads/` al arrancar desde `backend/`. MongoDB conserva las referencias por nombre en cada consulta. El directorio de archivos está excluido mediante `.gitignore`.

### Ciclo de vida de las citas

- **PROGRAMADA** es el estado inicial. Antes de su inicio se muestra **Programada**, durante su intervalo **En horario de atención** y desde su finalización **Pendiente de atención**. Estos indicadores son visuales y el paso del tiempo no actualiza MongoDB.
- **ATENDIDA** corresponde a una cita cuya consulta vinculada se guardó y cuyo cierre se completó. Solo se admite una consulta vinculada por cita. Si la consulta ya está guardada pero el cierre falla, el médico titular puede completarlo desde Agenda sin volver a capturar los datos clínicos.
- **CANCELADA** resulta de una cancelación manual de una cita programada o de una suspensión que afecta citas futuras programadas. Reactivar al médico o paciente no recupera las citas canceladas. Repetir una cancelación no genera otro aviso.

Citas y Agenda priorizan el horario en curso, luego las citas futuras más próximas, las pendientes más recientes y finalmente las atendidas o canceladas más recientes. Las citas antiguas sin duración registrada se interpretan como citas de 30 minutos. Un fallo de SMTP no revierte una operación ya persistida.

## Roles y permisos

La API aplica los permisos en Spring Security y en los controladores y servicios. Las rutas y acciones visibles en React siguen esas mismas restricciones.

| Operación | ADMIN | RECEPCIONISTA | MEDICO |
|---|---|---|---|
| Consultar, crear y editar cuentas del personal o restablecer contraseñas | Sí | No | No |
| Consultar médicos | Activos y suspendidos | Solo activos | Sin acceso al módulo |
| Crear y editar perfiles médicos y jornadas | Sí | No | No |
| Consultar datos básicos de pacientes | Activos y suspendidos | Solo activos | Activos y suspendidos por API; el módulo Pacientes lista activos |
| Registrar y editar pacientes activos | Sí | Sí | No |
| Capturar o actualizar alergias y antecedentes en el registro de pacientes | Sí | Sí, sin lectura de valores previos | No mediante el módulo Pacientes |
| Leer alergias y antecedentes registrados | Sí | No | Sí |
| Suspender o reactivar cuentas, médicos y pacientes | Sí, con protecciones administrativas | No | No |
| Consultar citas | Todas | Todas | Solo las propias |
| Consultar disponibilidad, programar y cancelar citas | Sí | Sí | No |
| Registrar consultas y completar el cierre de citas | No | No | Sí, consultas propias y citas asignadas |
| Consultar historiales, descargar adjuntos y reportes PDF | Sí | No | Sí |
| Cargar archivos clínicos | No | No | Sí, adjuntos a una consulta del paciente |
| Eliminar archivos clínicos | No | No | Solo de sus propias consultas |
| Eliminar físicamente pacientes, médicos o cuentas del personal | No | No | No |

El módulo administrativo de pacientes muestra datos básicos. Recepción puede capturar valores clínicos desde el formulario autorizado sin recibir los anteriores en las respuestas generales. Omitir los campos clínicos al editar datos administrativos conserva el valor guardado.

## Endpoints de la API REST

- **URL base local** · [http://localhost:8080/api](http://localhost:8080/api)
- **URL base desplegada** · [https://medisync-aragon-yo-u12x.foundathyon.dev/api](https://medisync-aragon-yo-u12x.foundathyon.dev/api)
- **Swagger UI local** · [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)

Envía `Authorization: Bearer TOKEN` en las rutas protegidas y `Content-Type: application/json` cuando la solicitud lleve un cuerpo JSON. Los valores entre llaves se sustituyen en la ruta. Los parámetros de consulta se añaden a la URL después de `?`. La carga de archivos usa `multipart/form-data`.

### Autenticación

| Método HTTP | Endpoint completo | Descripción de la operación | Roles autorizados | Parámetros relevantes | Código HTTP de respuesta exitosa |
|---|---|---|---|---|---|
| `POST` | `/api/auth/login` | Valida las credenciales de una cuenta activa y emite un JWT. | Público | **JSON** con `identificador` (usuario o correo) y `password`. | `200` |
| `POST` | `/api/auth/logout` | Devuelve un mensaje de confirmación del cierre de sesión. | Público | Sin parámetros ni cuerpo. | `200` |

Al cerrar sesión, el cliente descarta el JWT. El cierre no revoca automáticamente el token en el servidor.

### Gestión de usuarios

| Método HTTP | Endpoint completo | Descripción de la operación | Roles autorizados | Parámetros relevantes | Código HTTP de respuesta exitosa |
|---|---|---|---|---|---|
| `POST` | `/api/usuarios` | Crea una cuenta de administración o recepción. | `ADMIN` | **JSON** con los datos de usuario, `password` y `rol` (`ADMIN` o `RECEPCIONISTA`). | `201` |
| `GET` | `/api/usuarios` | Lista cuentas activas y, si se solicita, también las suspendidas. | `ADMIN` | **Consulta** con `incluirSuspendidos` (booleano opcional, `false` por defecto). | `200` |
| `GET` | `/api/usuarios/{id}` | Obtiene una cuenta activa o suspendida. | `ADMIN` | **Ruta** con `id` de usuario. | `200` |
| `PUT` | `/api/usuarios/{id}` | Actualiza los datos de una cuenta de administración o recepción. | `ADMIN` | **Ruta** con `id` de usuario. **JSON** con los datos de usuario. | `200` |
| `PATCH` | `/api/usuarios/{id}/estado` | Suspende o reactiva una cuenta. Protege contra la autosuspensión y la suspensión del último administrador activo. | `ADMIN` | **Ruta** con `id` de usuario. **JSON** con `activo` (booleano obligatorio). | `200` |
| `PATCH` | `/api/usuarios/{id}/password` | Restablece la contraseña e invalida las sesiones anteriores. | `ADMIN` | **Ruta** con `id` de usuario. **JSON** con `password` (mínimo de 8 caracteres y máximo de 72 bytes en UTF-8). | `204` |

Los datos de usuario en el cuerpo JSON son `username`, `nombre`, `apellidoPaterno`, `fechaNacimiento`, `correo`, `telefono` y, opcionalmente, `apellidoMaterno`. Las cuentas médicas se crean y sus datos se editan desde el módulo Médicos.

### Gestión de pacientes

| Método HTTP | Endpoint completo | Descripción de la operación | Roles autorizados | Parámetros relevantes | Código HTTP de respuesta exitosa |
|---|---|---|---|---|---|
| `POST` | `/api/pacientes` | Registra un paciente activo y devuelve sus datos básicos. | `ADMIN`, `RECEPCIONISTA` | **JSON** con los datos de paciente. | `201` |
| `GET` | `/api/pacientes` | Lista los datos básicos de pacientes activos. | `ADMIN`, `RECEPCIONISTA`, `MEDICO` | **Consulta** con `busqueda` (texto opcional que coincide parcialmente con el nombre o con ambos apellidos, sin distinguir mayúsculas). | `200` |
| `GET` | `/api/pacientes/{id}` | Obtiene los datos básicos de un paciente activo. | `ADMIN`, `RECEPCIONISTA`, `MEDICO` | **Ruta** con `id` de paciente. | `200` |
| `GET` | `/api/pacientes/todos` | Lista los datos básicos de pacientes activos y suspendidos. | `ADMIN`, `MEDICO` | Sin parámetros ni cuerpo. | `200` |
| `GET` | `/api/pacientes/{id}/datos-clinicos` | Obtiene las alergias y los antecedentes de un paciente activo o suspendido. | `ADMIN`, `MEDICO` | **Ruta** con `id` de paciente. | `200` |
| `PUT` | `/api/pacientes/{id}` | Actualiza un paciente activo y devuelve sus datos básicos. | `ADMIN`, `RECEPCIONISTA` | **Ruta** con `id` de paciente. **JSON** con los datos de paciente. | `200` |
| `PATCH` | `/api/pacientes/{id}/estado` | Suspende o reactiva un paciente. La suspensión cancela sus citas futuras programadas. | `ADMIN` | **Ruta** con `id` de paciente. **Consulta** con `activo` (booleano obligatorio). | `200` |

Los datos de paciente en el cuerpo JSON son `nombre`, `apellidoPaterno`, `apellidoMaterno`, `fechaNacimiento`, `telefono` y, opcionalmente, `correo`, `alergias` y `antecedentes`. `ADMIN` y `RECEPCIONISTA` pueden enviar los dos campos clínicos al registrar o editar. Al editar, omitir un campo clínico conserva su valor guardado. Las respuestas de datos básicos omiten ambos campos y su lectura está reservada a `ADMIN` y `MEDICO` en la ruta `datos-clinicos`.

### Gestión de médicos

| Método HTTP | Endpoint completo | Descripción de la operación | Roles autorizados | Parámetros relevantes | Código HTTP de respuesta exitosa |
|---|---|---|---|---|---|
| `POST` | `/api/medicos` | Crea un perfil médico y su cuenta vinculada con rol `MEDICO`. | `ADMIN` | **JSON** con los datos de médico y `password` inicial obligatorio. | `201` |
| `GET` | `/api/medicos` | Lista médicos activos y permite filtrar por especialidad. | `ADMIN`, `RECEPCIONISTA` | **Consulta** con `especialidad` (texto opcional, coincidencia exacta sin distinguir mayúsculas). | `200` |
| `GET` | `/api/medicos/{id}` | Obtiene un perfil médico activo. | `ADMIN`, `RECEPCIONISTA` | **Ruta** con `id` de médico. | `200` |
| `GET` | `/api/medicos/todos` | Lista médicos activos y suspendidos. | `ADMIN` | Sin parámetros ni cuerpo. | `200` |
| `PUT` | `/api/medicos/{id}` | Actualiza un perfil médico activo y su cuenta vinculada. | `ADMIN` | **Ruta** con `id` de médico. **JSON** con los datos de médico y `password` opcional. | `200` |
| `PATCH` | `/api/medicos/{id}/estado` | Suspende o reactiva el perfil y su cuenta. La suspensión cancela sus citas futuras programadas. | `ADMIN` | **Ruta** con `id` de médico. **Consulta** con `activo` (booleano obligatorio). | `200` |

Los datos de médico en el cuerpo JSON son `nombre`, `apellidoPaterno`, `telefono`, `especialidad`, `cedulaProfesional`, `username` y `correo`. Los campos `apellidoMaterno`, `fechaNacimiento` y `horariosLaborales` son opcionales. Cada intervalo de `horariosLaborales` contiene `dia`, `horaInicio` y `horaFin`. El campo anterior `horarios` admite una lista de cadenas.

### Citas y disponibilidad

| Método HTTP | Endpoint completo | Descripción de la operación | Roles autorizados | Parámetros relevantes | Código HTTP de respuesta exitosa |
|---|---|---|---|---|---|
| `POST` | `/api/citas` | Programa una cita dentro de la jornada del médico y valida los traslapes del médico y del paciente. | `ADMIN`, `RECEPCIONISTA` | **JSON** con `medicoId`, `pacienteId` y `fechaHora` (fecha y hora local ISO 8601). `motivo` y `duracionMinutos` son opcionales (15, 30, 45 o 60 minutos, con 30 por defecto). | `201` |
| `GET` | `/api/citas` | Lista todas las citas para administración y recepción, y solo las asignadas al médico que consulta. | `ADMIN`, `RECEPCIONISTA`, `MEDICO` | Sin parámetros ni cuerpo. | `200` |
| `GET` | `/api/citas/{id}` | Obtiene una cita. El médico solo puede consultar las que tiene asignadas. | `ADMIN`, `RECEPCIONISTA`, `MEDICO` | **Ruta** con `id` de cita. | `200` |
| `GET` | `/api/citas/disponibilidad` | Devuelve la jornada y las opciones de horario tomando en cuenta las citas del médico y del paciente. | `ADMIN`, `RECEPCIONISTA` | **Consulta** con `medicoId`, `pacienteId` y `fecha` (`AAAA-MM-DD`), todos obligatorios. `duracionMinutos` es opcional (15, 30, 45 o 60, con 30 por defecto). | `200` |
| `PATCH` | `/api/citas/{id}/cancelar` | Cancela una cita programada sin consulta vinculada. Si ya estaba cancelada, devuelve la cita. | `ADMIN`, `RECEPCIONISTA` | **Ruta** con `id` de cita. | `200` |

### Consultas, historial clínico y reportes PDF

| Método HTTP | Endpoint completo | Descripción de la operación | Roles autorizados | Parámetros relevantes | Código HTTP de respuesta exitosa |
|---|---|---|---|---|---|
| `POST` | `/api/consultas` | Registra una consulta para un paciente activo. Si está vinculada, completa el cierre de la cita asignada al médico. | `MEDICO` | **JSON** con `pacienteId`, `diagnostico` y `tratamiento`. `notasMedicas` y `citaId` son opcionales. El servidor asigna `medicoId` desde la sesión y genera `fechaConsulta`. | `201` |
| `GET` | `/api/consultas/paciente/{pacienteId}` | Devuelve el historial clínico del paciente, incluso si está suspendido. | `ADMIN`, `MEDICO` | **Ruta** con `pacienteId`. | `200` |
| `GET` | `/api/consultas/{id}` | Obtiene una consulta individual. | `ADMIN`, `MEDICO` | **Ruta** con `id` de consulta. | `200` |
| `GET` | `/api/consultas/{id}/pdf` | Genera y devuelve el reporte de una consulta como `application/pdf`. | `ADMIN`, `MEDICO` | **Ruta** con `id` de consulta. | `200` |
| `PATCH` | `/api/consultas/cita/{citaId}/cierre` | Completa el cierre de una cita a partir de su consulta ya guardada. | `MEDICO` titular de la cita y autor de la consulta | **Ruta** con `citaId`. Sin cuerpo. | `204` |

Si el registro guardó la consulta pero quedó pendiente el cierre, el médico activo asignado a la cita y autor de la consulta puede usar el `PATCH` para marcarla como `ATENDIDA` sin volver a enviar los datos clínicos. Si el cierre ya se completó y la consulta coincide con la cita, repetir la petición devuelve `204`.

### Archivos clínicos

| Método HTTP | Endpoint completo | Descripción de la operación | Roles autorizados | Parámetros relevantes | Código HTTP de respuesta exitosa |
|---|---|---|---|---|---|
| `POST` | `/api/archivos/subir` | Guarda un adjunto, lo vincula a la consulta del paciente indicado y devuelve `fileName`. | `MEDICO` | **Multipart** (`multipart/form-data`) con `file` (binario), `consultaId` y `pacienteId` (campos de texto). Los tres son obligatorios. | `201` |
| `GET` | `/api/archivos/descargar/{fileName}` | Descarga un archivo vinculado a una consulta. | `ADMIN`, `MEDICO` | **Ruta** con el `fileName` devuelto al subirlo, incluida la extensión. | `200` |
| `DELETE` | `/api/archivos/{consultaId}/{fileName}` | Elimina el archivo y su vínculo con la consulta. | `MEDICO` activo y autor de la consulta | **Ruta** con `consultaId` y `fileName` (incluida la extensión). | `204` |

Se aceptan PDF, JPEG y PNG, validados por su encabezado binario. El límite es de 5 MiB por archivo y 6 MiB por solicitud multipart.

### Códigos HTTP

| Código | Significado |
|---|---|
| `200` | Solicitud exitosa con contenido en la respuesta. |
| `201` | Recurso creado. |
| `204` | Operación exitosa sin cuerpo de respuesta. |
| `400` | Solicitud con parámetros o datos inválidos. |
| `401` | Credenciales de inicio de sesión inválidas, o autenticación ausente o inválida en una ruta protegida. |
| `403` | Acceso denegado, por ejemplo, por falta de permisos o por una cuenta suspendida al iniciar sesión. |
| `404` | Recurso no encontrado para la operación solicitada. |
| `409` | Conflicto con el estado actual de los datos, por ejemplo, un traslape de citas o un correo ya registrado. |
| `500` | Error interno del servidor, por ejemplo, un fallo al almacenar un adjunto. |

### Ejemplo de petición autenticada

El ejemplo lista las citas visibles para el rol asociado al token. Sustituye `TOKEN_FICTICIO` por el JWT devuelto al iniciar sesión.

```bash
curl --header 'Authorization: Bearer TOKEN_FICTICIO' \
  'http://localhost:8080/api/citas'
```

## Tecnologías

| Capa | Tecnologías |
|---|---|
| Backend y seguridad | Java 21, Spring Boot 4.1.1, Spring Security, Spring Data MongoDB, BCrypt y JWT con JJWT 0.12.6. Gradle Wrapper 9.7.1. |
| Frontend | JavaScript, React 19.3.1, React Router 7.18.6, Axios 1.21.1, Lucide React 1.87.0 y CSS. Vite 8.3.7 según el archivo de bloqueo. |
| Datos y ejecución local | MongoDB 7.0. Docker Compose inicia el contenedor de la base de datos. |
| PDF y correo | OpenPDF 1.3.30 y Spring Mail con JavaMailSender sobre Gmail SMTP. |
| Desarrollo y pruebas | JUnit, Mockito, Spring Security Test, ESLint, Vitest 5.1.2, Testing Library 16.3.3, jsdom, Postman y k6. |

## Arquitectura

MediSync es una aplicación cliente-servidor. El navegador ejecuta React y consume la API REST. El backend autentica el JWT, comprueba la versión de sesión y aplica las reglas de negocio antes de acceder a los datos.

### Componentes

```mermaid
flowchart LR
    U["Personal de la clínica"] --> N["Navegador"]
    N --> F["Frontend React"]
    F -->|"API REST y JWT Bearer"| B["Spring Boot"]
    B --> J["Spring Security: autenticación JWT y autorización"]
    J --> M[("MongoDB")]
    B --> A["Almacenamiento local de adjuntos"]
    B --> P["Generación de PDF con OpenPDF"]
    B --> S["JavaMailSender y Gmail SMTP"]
    S --> D["Paciente destinatario"]
```

### Casos de uso principales

```mermaid
flowchart LR
    A["ADMIN"] --> U["Administrar cuentas, médicos y jornadas"]
    A --> S["Suspender o reactivar registros"]
    A --> P["Registrar y actualizar pacientes"]
    R["RECEPCIONISTA"] --> P
    A --> C["Programar y cancelar citas"]
    R --> C
    R --> L["Consultar médicos activos"]
    A --> H["Consultar ficha e historial, descargar archivos y PDF"]
    M["MEDICO"] --> H
    M --> G["Consultar agenda propia y atender citas"]
    G --> Q["Registrar consultas y completar cierres"]
    M --> Q
    M --> F["Cargar adjuntos y eliminar los de sus consultas"]
    C --> E["Notificar por correo al paciente"]
    S --> E
```

### Modelo de datos

```mermaid
erDiagram
    USUARIO ||--o| MEDICO : vincula
    MEDICO ||--o{ CITA : atiende
    PACIENTE ||--o{ CITA : agenda
    MEDICO ||--o{ CONSULTA : registra
    PACIENTE ||--o{ CONSULTA : tiene
    CITA |o--o| CONSULTA : vincula

    USUARIO {
        string id PK
        string username
        string correo
        string passwordHash
        string rol
        boolean activo
        string versionSesion
    }
    MEDICO {
        string id PK
        string usuarioId FK
        string especialidad
        string cedulaProfesional
        array horariosLaborales
        array horarios
        boolean activo
    }
    PACIENTE {
        string id PK
        date fechaNacimiento
        string correo
        string telefono
        string alergias
        string antecedentes
        boolean activo
    }
    CITA {
        string id PK
        string medicoId FK
        string pacienteId FK
        datetime fechaHora
        int duracionMinutos
        string motivo
        string estado "PROGRAMADA, ATENDIDA o CANCELADA"
    }
    CONSULTA {
        string id PK
        string medicoId FK
        string pacienteId FK
        string citaId FK "Opcional"
        datetime fechaConsulta
        string diagnostico
        string tratamiento
        string notasMedicas
        array archivos "Referencias a archivos locales"
    }
```

Las entidades corresponden a las colecciones `usuarios`, `medicos`, `pacientes`, `citas` y `consultas`. Las referencias se validan en la aplicación y el índice único parcial sobre `consultas.citaId` permite varias consultas independientes. Cada entrada de `horariosLaborales` contiene `dia`, `horaInicio` y `horaFin`. El campo anterior `horarios` conserva sus cadenas y solo se interpreta cuando los intervalos son inequívocos.

## Estructura del repositorio

```text
Expedientes-Medicos-TEP/
├── backend/
│   ├── src/main/java/mx/unam/aragon/tsp/medisync/
│   │   ├── config/            # MongoDB, índices y cuentas iniciales
│   │   ├── security/          # JWT, CORS y reglas de acceso
│   │   ├── controllers/       # API REST
│   │   ├── dtos/
│   │   ├── models/
│   │   ├── repositories/
│   │   └── services/
│   ├── src/main/resources/application.properties
│   ├── src/test/
│   ├── .env.example
│   ├── build.gradle
│   ├── gradle/wrapper/
│   ├── gradlew
│   └── gradlew.bat
├── frontend/
│   ├── src/
│   │   ├── auth/
│   │   ├── components/
│   │   ├── hooks/
│   │   ├── layouts/
│   │   ├── pages/
│   │   ├── routes/
│   │   ├── services/
│   │   ├── styles/
│   │   └── utils/             # Pruebas junto a los módulos en src/
│   ├── package.json
│   ├── package-lock.json
│   └── vite.config.js
├── docs/
│   ├── GUIA_EQUIPO.md
│   ├── DISENO.md
│   └── diseño/
├── postman/
├── k6/
│   ├── README.md
│   └── medisync-test.js
├── docker-compose.yml
├── .env.example
└── README.md
```

## Instalación y ejecución local

### 1. Preparar el entorno

Necesitas Git, JDK 21, Node.js **22.13 o posterior dentro de la rama 22**, o Node.js **24**, npm, Docker y Docker Compose. Postman y k6 son opcionales y se usan para las verificaciones de API y rendimiento.

```bash
git clone https://github.com/Lowz13/Expedientes-Medicos-TEP.git
cd Expedientes-Medicos-TEP
cp .env.example .env
cp backend/.env.example backend/.env
```

Edita las copias locales y sustituye los valores de ejemplo por valores propios. Spring Boot lee `backend/.env` cuando se ejecuta desde `backend/`. También admite las variables del entorno del proceso.

| Archivo | Variables |
|---|---|
| `.env` y `backend/.env` | `MONGO_INITDB_ROOT_USERNAME`, `MONGO_INITDB_ROOT_PASSWORD`, `MONGO_INITDB_DATABASE` y `MONGO_PORT`. Deben coincidir entre ambos archivos. El puerto de ejemplo es `27017`. |
| `backend/.env` | `MONGO_HOST` vale `localhost` para el backend ejecutado en la máquina anfitriona. Usa un secreto aleatorio de al menos 32 bytes en `JWT_SECRET`. |
| `backend/.env` | `APP_ADMIN_USERNAME`, `APP_ADMIN_PASSWORD`, `APP_RECEPCION_USERNAME` y `APP_RECEPCION_PASSWORD` configuran las cuentas iniciales. El arranque las crea si su nombre de usuario aún no existe. |
| `backend/.env` | `MAIL_USERNAME` y `MAIL_PASSWORD` configuran el remitente Gmail y su contraseña de aplicación. |

Para enviar correos, activa la verificación en dos pasos en la cuenta emisora y genera una [contraseña de aplicación de Google](https://myaccount.google.com/apppasswords). Pon la dirección emisora en `MAIL_USERNAME` y la contraseña de aplicación en `MAIL_PASSWORD`. El backend ya usa `smtp.gmail.com:587` con autenticación y STARTTLS.

### 2. Iniciar MongoDB y el backend

Ejecuta desde la raíz. Compose inicia únicamente **MongoDB**, con persistencia en `.mongo_data/`.

```bash
docker compose up -d mongodb
docker compose ps
```

En una terminal, desde la raíz:

```bash
cd backend
./gradlew bootRun
```

En Windows usa `.\gradlew.bat bootRun` desde `backend/`. La API queda disponible en `http://localhost:8080/api` y Swagger UI en `http://localhost:8080/swagger-ui.html`. El arranque crea el índice de consultas vinculadas, por lo que MongoDB debe estar disponible. Si reutilizas el directorio de datos de MongoDB, las variables de inicialización de Docker no cambian las credenciales ya creadas.

### 3. Iniciar el frontend

En otra terminal, desde la raíz:

```bash
cd frontend
npm ci
npm run dev
```

Abre **http://localhost:5173** e inicia sesión con una de las cuentas iniciales. El cliente apunta al backend en `localhost:8080` y la API admite el origen `http://localhost:5173`. Mantén libre el puerto de Vite para usar esa configuración. Para que Agenda y los avisos coincidan, configura el navegador y el backend con la hora local de la clínica. Las citas usan fechas sin desplazamiento UTC.

## Pruebas y calidad

### Backend

Desde `backend/`, con MongoDB disponible y las variables de entorno configuradas:

```bash
./gradlew compileJava
./gradlew test
./gradlew build
```

JUnit, Mockito y Spring Security Test cubren, entre otros casos, autenticación, permisos, datos clínicos, jornadas, disponibilidad, suspensiones, notificaciones simuladas, concurrencia y recuperación de cierres. La suite incluye una prueba de arranque del contexto de Spring.

### Frontend

Desde `frontend/`, después de `npm ci`:

```bash
npm run lint
npm run test
npm run build
```

En equipos con recursos limitados, usa `npm run test -- --maxWorkers=1`. Vitest y Testing Library cubren la expiración de sesión, rutas protegidas, errores 403 y 404, estados visuales, ordenamiento de citas y navegación para registrar o recuperar una consulta.

### Postman

- **Postman.** Importa la [colección de módulos clínicos](postman/MediSync%20-%20Backend%20B%20%28M%C3%B3dulos%20Cl%C3%ADnicos%29.postman_collection.json). Usa `baseUrl=http://localhost:8080`, solicita un token con `POST /api/auth/login` y configura **Bearer Token** según el rol que se esté probando. Usa identificadores de registros de prueba y un PDF o imagen ficticia para la carga. La colección conserva autenticación básica, valores fijos y payloads de una versión anterior. Adapta esos elementos antes de ejecutarla.

### Pruebas de rendimiento

Con Grafana k6 v2.3.0 se realizaron tres Smoke Tests de lectura autenticada en Foundathyon, con 3, 3 y 6 usuarios virtuales. Los tres obtuvieron un 100 % de validaciones exitosas y un 0 % de errores HTTP. El p95 fue de 540.70, 496.74 y 351.67 ms, respectivamente. Los dos últimos cumplieron los tres criterios de aceptación. La ejecución del Load Test de 60 segundos sigue pendiente.

- [Guía de ejecución, métricas y resultados](k6/README.md).
- Reportes originales disponibles en el equipo de pruebas. [Tres usuarios](k6/reporte-smoke-web.html) · [Seis usuarios](k6/reporte-6-usuarios-web.html).
- Copias revisadas para compartir. [Tres usuarios](k6/publicacion/reporte-smoke-web.html) · [Seis usuarios](k6/publicacion/reporte-6-usuarios-web.html).
- [Dirección prevista de GitHub Pages](https://lowz13.github.io/Expedientes-Medicos-TEP/), disponible después de habilitar Pages y ejecutar el workflow.

## Seguridad, privacidad y limitaciones

- Las contraseñas se almacenan con hash BCrypt. El filtro JWT comprueba la firma, el vencimiento y el estado y la versión de sesión de la cuenta. El cierre de sesión en el navegador descarta el token local.
- Utiliza datos ficticios en demostraciones y pruebas. Mantén fuera del repositorio los archivos `.env`, contraseñas, tokens y expedientes. `.gitignore` excluye las configuraciones locales, los datos de MongoDB y `backend/uploads/`.
- Los perfiles, cuentas y expedientes se conservan mediante suspensión. El acceso clínico se concede según el rol y los adjuntos se sirven mediante la API autorizada.
- MongoDB local funciona como instancia standalone. El registro de la consulta y el cierre de la cita se escriben por separado. El médico correspondiente puede completar un cierre pendiente de forma idempotente. La coordinación de altas, cancelaciones y suspensiones opera dentro de una instancia del backend.
- Los adjuntos se guardan en disco local. La entrega de correos depende de SMTP y no cuenta con una cola persistente de reintentos. La prevención de avisos duplicados se basa en notificar solo tras una transición persistida de la cita.
- MediSync es un proyecto académico para ejecución y evaluación local. Su alcance excluye un portal para pacientes, facturación, inventario y recordatorios programados. No se declara un despliegue de producción ni certificación sanitaria.
