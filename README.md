# MediSync — Sistema de Gestión Clínica

> **Estado:** proyecto académico en desarrollo. Esta documentación describe el alcance acordado y distingue las funciones implementadas de las pendientes. **Fecha de entrega: 1 de diciembre de 2026.**

Repositorio: https://github.com/Lowz13/Expedientes-Medicos-TEP

## 1. Propósito y alcance

MediSync es una aplicación web para apoyar la administración de una clínica: gestionar pacientes, médicos y citas; documentar consultas e historiales clínicos; adjuntar y recuperar archivos; generar un reporte PDF; y enviar confirmaciones reales por correo. **Los pacientes no tienen cuenta de acceso.**

El equipo acordó **desarrollar únicamente las funcionalidades necesarias para cumplir los requisitos académicos y el flujo clínico definido**. No se agregarán módulos o características opcionales durante esta entrega.

### Funciones incluidas en el alcance

1. Inicio y cierre de sesión con permisos para **Administrador, Recepcionista y Médico**.
2. Gestión de pacientes y médicos según permisos del rol.
3. Gestión de citas y consulta de agenda, con validación de disponibilidad del médico.
4. Registro de consultas y consulta de historial clínico por personal médico autorizado.
5. Carga y recuperación autorizada de una imagen o un documento PDF asociado a un paciente o consulta.
6. Generación y descarga de un **reporte de consulta en PDF**.
7. **Correo electrónico real** de confirmación de cita mediante SMTP.
8. Persistencia de datos mediante MongoDB.
9. Aplicación ejecutable para la demostración mediante **Docker Compose local o despliegue en la nube**, según la modalidad elegida por el equipo.
10. Pruebas de API con Postman y prueba de rendimiento con k6, con resultados documentados.
11. Repositorio GitHub, documentación, **tres diagramas**, instrucciones de ejecución y demostración.

### Fuera de alcance

Portal o cuentas de pacientes; pagos, facturación e inventario; videollamadas; aplicación móvil; calendario avanzado; recordatorios programados; bandeja o centro de notificaciones interno; analítica, gráficos o reportes administrativos adicionales; módulo de auditoría independiente; integraciones externas distintas del correo requerido. Si el diseño de Stitch incluye alguna de estas opciones, se ocultará o descartará en esta entrega.

## 2. Tecnologías

| Capa | Tecnología acordada | Objetivo |
|---|---|---|
| Frontend | React, Vite, React Router, Axios, Bootstrap/CSS | Interfaz e integración con API |
| Backend | Java 21, Spring Boot 4.1.1, Gradle | API REST y lógica |
| Datos | MongoDB + Spring Data MongoDB | Persistencia |
| Seguridad | Spring Security, BCrypt y validaciones | Autenticación y autorización |
| PDF | PDFBox u OpenPDF, a definir en implementación | Generar reporte |
| Correo | Spring Mail + Gmail SMTP | Confirmación real |
| Despliegue | Docker Compose o nube | Demostración |
| Pruebas | Postman y k6 | API y rendimiento |
| Diseño | Google Stitch, diseño A; Inter y paleta acordada | Consistencia visual |

No todas las dependencias indicadas están instaladas todavía. La tabla representa las **decisiones técnicas para el desarrollo**.

## 3. Roles y permisos

| Operación | Administrador | Recepcionista | Médico |
|---|:---:|:---:|:---:|
| Iniciar sesión | Sí | Sí | Sí |
| Gestionar cuentas y médicos | Sí | No | No |
| Registrar, consultar y editar datos generales de pacientes | Sí | Sí | Consulta necesaria |
| Agendar, consultar y cancelar citas | Sí | Sí | Consultar sus citas |
| Consultar historial clínico | No | No | Sí |
| Registrar consultas | No | No | Sí, propias |
| Adjuntar y descargar documentos clínicos | No | No | Sí, autorizado |
| Generar reporte clínico PDF | No | No | Sí |
| Modificar consultas de otro médico | No | No | No |

**Regla:** los permisos se validan en el backend, no solo ocultando elementos en React. Los médicos autorizados pueden consultar historiales de pacientes, pero no editar consultas creadas por otros médicos. Los roles administrativos no acceden al contenido clínico confidencial.

## 4. Arquitectura

Aplicación web cliente-servidor, sin microservicios.

### Diagrama 1. Componentes

```mermaid
flowchart LR
    U[Administrador / Recepcionista / Médico] --> F[Frontend React]
    F -->|API REST JSON| B[Backend Spring Boot]
    B --> M[(MongoDB)]
    B --> A[Almacenamiento de archivos]
    B --> P[Generador PDF]
    B --> S[Gmail SMTP]
```

### Diagrama 2. Casos de uso por rol

```mermaid
flowchart LR
    A[Administrador] --> U[Gestionar cuentas y médicos]
    A --> P[Gestionar pacientes]
    A --> C[Gestionar citas]
    R[Recepcionista] --> P
    R --> C
    C --> E[Confirmación de cita por correo]
    M[Médico] --> G[Consultar su agenda]
    M --> H[Consultar historial]
    M --> N[Registrar consulta]
    M --> D[Adjuntar archivo]
    M --> PDF[Descargar reporte PDF]
```

### Diagrama 3. Modelo lógico de datos previsto

```mermaid
erDiagram
    USUARIOS ||--o| MEDICOS : perfil
    PACIENTES ||--o{ CITAS : tiene
    MEDICOS ||--o{ CITAS : atiende
    PACIENTES ||--o{ CONSULTAS : registra
    MEDICOS ||--o{ CONSULTAS : realiza
    CITAS |o--o| CONSULTAS : origina
    PACIENTES ||--o{ ARCHIVOS : contiene
    CONSULTAS |o--o{ ARCHIVOS : adjunta
```

Este esquema es un **modelo lógico de referencia**: las relaciones se validarán en Spring Boot; MongoDB no establece claves foráneas relacionales. Los campos y endpoints se documentarán según se implementen realmente.

## 5. Estructura del repositorio

```text
Expedientes-Medicos-TEP/
├── backend/
│   ├── src/main/java/mx/unam/aragon/tsp/medisync/
│   │   ├── MedisyncApplication.java
│   │   ├── config/
│   │   ├── security/
│   │   ├── controllers/
│   │   ├── dtos/
│   │   ├── models/
│   │   ├── repositories/
│   │   └── services/
│   ├── src/main/resources/
│   ├── src/test/
│   ├── build.gradle
│   ├── settings.gradle
│   ├── gradle/
│   └── gradlew
├── frontend/                 # Preparado; inicialización React pendiente
├── docs/
│   ├── GUIA_EQUIPO.md
│   ├── DISENO.md
│   └── diseño/
├── postman/
├── k6/
├── docker-compose.yml        # Pendiente
├── .env.example              # Pendiente; sin secretos
└── README.md
```

Las líneas marcadas **Pendiente** describen archivos que todavía no existen; no deben interpretarse como implementados. Los paquetes vacíos contienen `.gitkeep` y se completarán a medida que avance el trabajo.

## 6. Estado verificado al reorganizar el repositorio

- `backend/` contiene el proyecto Spring Boot/Gradle, con Java 21 y dependencia `spring-boot-starter-data-mongodb`.
- Se verificó `cd backend && ./gradlew clean compileJava` con resultado **BUILD SUCCESSFUL**.
- Existen los controladores y DTO de pacientes y citas; **actualmente utilizan listas en memoria** y necesitan migración a MongoDB.
- La configuración local incluye `spring.data.mongodb.uri=mongodb://localhost:27017/medisync_db`. **No se ha verificado aquí una conexión real a MongoDB.**
- El frontend React y las funciones de seguridad, envío real de correo, PDF, archivos y despliegue están pendientes de implementar/integrar.
- No afirmar que una funcionalidad está terminada hasta demostrarla mediante ejecución o prueba.

## 7. Instalación y ejecución

### 7.1. Requisitos

- Git
- Java JDK 21
- Node.js y npm
- Docker y Docker Compose
- Cuenta Gmail con verificación en dos pasos (para enviar correos reales)

### 7.2. Instalación desde cero

Clonar el repositorio:

```bash
git clone https://github.com/Lowz13/Expedientes-Medicos-TEP.git
cd Expedientes-Medicos-TEP
```

Crear los archivos de configuración a partir de las plantillas:

```bash
cp .env.example .env
cp backend/.env.example backend/.env
```

Editar ambos archivos `.env` y establecer valores propios.

El archivo `.env` principal configura MongoDB para Docker Compose.

El archivo `backend/.env` configura las variables necesarias para Spring Boot, incluyendo MongoDB, JWT, cuentas iniciales y SMTP.

**Importante:** los datos de MongoDB deben coincidir en ambos archivos.

Las variables también pueden configurarse directamente en el entorno del sistema. Si ya existen y funcionan, no es necesario duplicarlas en `backend/.env`.

Los archivos `.env` contienen credenciales privadas y están excluidos de Git mediante `.gitignore`.

### 7.3. Iniciar MongoDB

Desde la raíz del repositorio:

```bash
docker compose up -d
```

Comprobar que el contenedor esté funcionando:

```bash
docker compose ps
```

### 7.4. Iniciar el backend

En otra terminal:

```bash
cd backend
./gradlew bootRun
```

En Windows:

```powershell
cd backend
.\gradlew.bat bootRun
```

El backend utiliza normalmente el puerto `8080`.

### 7.5. Iniciar el frontend

En otra terminal, desde la raíz del repositorio:

```bash
cd frontend
npm install
npm run dev
```

Abrir la dirección indicada por Vite, normalmente:

http://localhost:5173

### 7.6. Configurar Gmail SMTP

Esta sección también sirve para integrantes que **ya tienen MediSync funcionando y únicamente necesitan habilitar el envío de correos reales**.

No es necesario reinstalar MongoDB, cambiar JWT ni volver a configurar las cuentas existentes.

**Paso 1. Preparar Gmail**

Utilizar una cuenta Gmail con verificación en dos pasos activada.

Crear una contraseña de aplicación desde:

https://myaccount.google.com/apppasswords

La contraseña de aplicación es distinta de la contraseña habitual de Gmail.

**Paso 2. Configurar las credenciales**

En `backend/.env`, agregar:

```properties
MAIL_USERNAME=correo_emisor@gmail.com
MAIL_PASSWORD=CONTRASENA_DE_APLICACION
```

Sustituir los valores de ejemplo por los propios. No compartirlos ni subirlos a GitHub.

Si no existe `backend/.env`, crearlo.

**Paso 3. Verificar la configuración SMTP**

En `backend/src/main/resources/application.properties` deben estar configurados los siguientes valores:

```properties
spring.mail.host=smtp.gmail.com
spring.mail.port=587
spring.mail.username=${MAIL_USERNAME}
spring.mail.password=${MAIL_PASSWORD}
spring.mail.properties.mail.smtp.auth=true
spring.mail.properties.mail.smtp.starttls.enable=true
spring.mail.properties.mail.smtp.starttls.required=true
```

En la versión actualizada del proyecto estos valores ya deberían estar establecidos, por lo que normalmente no será necesario modificarlos.

**Paso 4. Reiniciar Spring Boot**

Desde `backend/`:

```bash
./gradlew bootRun
```

Si el servidor ya estaba ejecutándose, detenerlo primero y volverlo a iniciar.

**Paso 5. Probar el correo**

1. Iniciar sesión como ADMIN o RECEPCIONISTA.
2. Verificar que exista un paciente de prueba con un correo real.
3. Registrar una cita con un médico y horario disponibles.
4. Revisar la bandeja de entrada o Spam del paciente.

El asunto del mensaje es:

**Confirmación de Cita Médica - MediSync**

El backend intenta enviar el correo después de guardar la cita. Un fallo de SMTP no necesariamente impide que la cita quede registrada.

### 7.7. Problemas frecuentes

- **No inicia MongoDB:** comprobar Docker y las variables del `.env` principal.
- **Error de autenticación de MongoDB:** comprobar que coincidan las credenciales utilizadas por Spring Boot y Docker.
- **Spring Boot no encuentra variables:** verificar `backend/.env` y las variables del entorno.
- **Gmail rechaza el inicio de sesión:** comprobar la contraseña de aplicación y la verificación en dos pasos.
- **No llega el correo:** revisar Spam y los registros de Spring Boot.
- **Error 401:** iniciar sesión y comprobar que se esté enviando un JWT válido.
- **Error 409 al registrar una cita:** el médico ya tiene una cita activa en ese horario.

### 7.8. Seguridad

Nunca subir al repositorio:

- Archivos `.env` con credenciales.
- Contraseñas de Gmail o contraseñas de aplicación.
- Claves secretas JWT reales.
- Datos personales o documentos médicos reales.

Los archivos `.env.example` son únicamente plantillas y deben contener valores ficticios.

## 8. API y pruebas

Los únicos endpoints básicos identificados en el código de partida son `GET/POST /api/pacientes` y `GET/POST /api/citas`, actualmente **sin persistencia**. Los endpoints para autenticación, médicos, historiales, consultas, archivos y PDF se acordarán entre frontend y backend y se registrarán en la colección Postman. No presentar rutas futuras como funcionales.

- **Postman:** casos positivos, errores de validación, permisos, persistencia, archivos y PDF; guardar colección sin credenciales.
- **k6:** ejecutar una prueba de carga controlada sobre endpoints desarrollados, con datos ficticios; conservar script, resultados y condiciones de la prueba. Evitar el envío masivo de correos reales.
- **Demostración:** login por rol; paciente y médico; cita y correo recibido; consulta e historial; archivo; reporte PDF; persistencia y evidencias Postman/k6.

## 9. Seguridad básica y datos de prueba

Usar datos ficticios, contraseñas almacenadas con hash BCrypt, permisos validados en backend, archivos protegidos y variables de entorno para secretos. **Nunca subir `.env`, contraseñas de aplicación de Gmail, credenciales, documentos médicos reales o datos sensibles**. El correo de confirmación no debe incluir diagnósticos.

## 10. Documentación y colaboración

- [Guía del equipo](docs/GUIA_EQUIPO.md): responsables, reparto de tareas, Git, Conventional Commits y flujo de PR hasta el merge.
- [Reglas de diseño](docs/DISENO.md): identidad visual acordada en Google Stitch, pantallas por rol y criterios de implementación.
- `docs/diseño/`: exportaciones o capturas autorizadas de Stitch, cuando el equipo las incorpore.
- Cada cambio funcional se desarrolla en una rama y se integra a `main` mediante Pull Request revisado.

## 11. Entregables académicos

Aplicación demostrable, al menos un reporte PDF, carga y recuperación de archivo, correo real, GitHub con historial de colaboración, pruebas Postman y k6, documentación con tres diagramas y guía de ejecución, y presentación de demostración. El despliegue será local con Docker o en nube conforme al criterio docente; **no es necesario desarrollar ambos métodos**.
