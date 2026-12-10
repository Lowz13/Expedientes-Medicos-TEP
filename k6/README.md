# Pruebas de rendimiento de MediSync con Grafana k6

Grafana k6 ejecuta escenarios de prueba de rendimiento definidos en JavaScript. En MediSync se utiliza para medir cómo responde la API a lecturas concurrentes de cuentas del personal. Las tres pruebas documentadas se ejecutaron con **Grafana k6 v2.3.0** contra la aplicación desplegada en Foundathyon. Todas las peticiones de los escenarios fueron **GET autenticados con JWT**. Los scripts descartan los cuerpos de respuesta y comprueban el código HTTP.

## Escenarios

- **Smoke Test.** Ejecuta una iteración por usuario virtual (VU). Sirve para confirmar que las operaciones seleccionadas responden correctamente y que la latencia queda dentro del umbral bajo una carga pequeña. Los scripts de tres y seis usuarios reproducen los escenarios documentados.
- **Load Test.** Repite las lecturas durante una carga sostenida para observar la latencia y los errores a lo largo del tiempo. `medisync-load-test.js` configura un VU constante por cuenta durante 60 segundos, con hasta 10 segundos para terminar las iteraciones en curso. Este escenario todavía no se ha ejecutado. Su ejecución remota queda pendiente de confirmar las condiciones de uso de Foundathyon.

### Operaciones por rol

Todas las rutas de la tabla son relativas a `BASE_URL`, que ya incluye `/api`.

| Rol | Lecturas evaluadas | Endpoints |
| --- | --- | --- |
| Administrador | Pacientes, médicos, citas y cuentas del personal. | `GET /pacientes`, `GET /medicos`, `GET /citas`, `GET /usuarios` |
| Recepcionista | Listados de pacientes, médicos y citas disponibles para su rol. | `GET /pacientes`, `GET /medicos`, `GET /citas` |
| Médico | Listado de pacientes y agenda de la cuenta autenticada. | `GET /pacientes`, `GET /citas` |

En las dos primeras pruebas se usó una cuenta por rol. La tercera utilizó seis cuentas distintas, con un administrador, un recepcionista y cuatro médicos. El Load Test de seis usuarios tiene configuradas las mismas rutas por rol que el Smoke Test de seis usuarios.

`medisync-test.js` permite añadir opcionalmente `GET /consultas/paciente/:id` para el administrador y el médico mediante `PACIENTE_ID`. Omite esa variable para reproducir el alcance de nueve peticiones. Si se usa, debe apuntar a un paciente ficticio del entorno de pruebas. El script también tiene un modo local `MODO=carga` con incremento gradual de VUs, distinto del escenario de seis usuarios constantes.

## Requisitos y ejecución

- Instala Grafana k6. Las evidencias se generaron con la versión 2.3.0.
- Para probar en local, inicia MongoDB y el backend según la [guía del proyecto](../README.md#instalación-y-ejecución-local). Usa cuentas de prueba habilitadas y datos ficticios.
- Obtén un JWT vigente por cuenta mediante el inicio de sesión habitual. Introduce únicamente el valor del JWT, sin el prefijo `Bearer`. Los scripts agregan ese prefijo al enviar la petición.

Comandos para Bash desde la raíz del repositorio:

```bash
export BASE_URL=http://localhost:8080/api
```

Los scripts también usan esa URL local por omisión. Para una ejecución remota autorizada, usa la URL HTTPS del despliegue con el sufijo `/api`. Ajusta el host si cambia el despliegue:

```bash
export BASE_URL=https://medisync-aragon-yo-u12x.foundathyon.dev/api
export AUTORIZAR_REMOTO=si
```

Define `AUTORIZAR_REMOTO=si` únicamente cuando la prueba remota esté autorizada. El Load Test remoto sigue pendiente.

Carga los JWT en variables de entorno de la terminal. La lectura silenciosa evita mostrar los valores y dejar los JWT escritos en el historial de comandos. Evita incluirlos en archivos versionados, comandos, registros o reportes.

```bash
read -rsp 'JWT administrador: ' TOKEN_ADMIN; printf '\n'
read -rsp 'JWT recepción: ' TOKEN_RECEPCION; printf '\n'
read -rsp 'JWT médico: ' TOKEN_MEDICO; printf '\n'
export TOKEN_ADMIN TOKEN_RECEPCION TOKEN_MEDICO

MODO=smoke k6 run k6/medisync-test.js
```

Para los escenarios de seis usuarios conserva `TOKEN_ADMIN` y `TOKEN_RECEPCION` y carga los JWT de cuatro cuentas médicas distintas. Los scripts de seis usuarios comprueban que los seis valores sean distintos.

```bash
for numero in 1 2 3 4; do
  variable="TOKEN_MEDICO_${numero}"
  read -rsp "JWT médico ${numero}: " "$variable"
  printf '\n'
  export "$variable"
done

k6 run k6/medisync-6-usuarios.js

# Ejecución futura del escenario sostenido en el entorno local
BASE_URL=http://localhost:8080/api k6 run k6/medisync-load-test.js
```

Al terminar, cierra la terminal o limpia las variables de sesión:

```bash
unset TOKEN_ADMIN TOKEN_RECEPCION TOKEN_MEDICO
unset TOKEN_MEDICO_1 TOKEN_MEDICO_2 TOKEN_MEDICO_3 TOKEN_MEDICO_4
unset AUTORIZAR_REMOTO BASE_URL
```

### Generar y abrir un reporte HTML

Con la URL y las variables del escenario ya configuradas, activa el panel web mediante `K6_WEB_DASHBOARD=true`. Define `K6_WEB_DASHBOARD_EXPORT` con un nombre de salida local distinto al de las evidencias publicables. Para pruebas de unos cinco segundos, un período de agregación de un segundo permite incluir gráficos, ya que el panel los incluye si la ejecución supera tres períodos. [Panel web de Grafana k6](https://grafana.com/docs/k6/latest/results-output/web-dashboard/)

```bash
K6_WEB_DASHBOARD=true K6_WEB_DASHBOARD_PERIOD=1s K6_WEB_DASHBOARD_PORT=-1 \
  K6_WEB_DASHBOARD_EXPORT=k6/reporte-nuevo-local.html \
  MODO=smoke k6 run k6/medisync-test.js
```

Abre el HTML con un navegador al terminar. Para exportar otro escenario usa su comando y un nombre de salida distinto. Revisa los datos incrustados antes de compartir cualquier exportación nueva.

## Métricas y criterios de aceptación

| Métrica | Interpretación | Umbral |
| --- | --- | --- |
| VUs | Usuarios virtuales que ejecutan el escenario en paralelo. | — |
| `checks` | Proporción de validaciones exitosas. Cada petición intenta validar que el código de respuesta sea HTTP 200. | **100 %** (`rate==1`) |
| `http_reqs` | Total de peticiones HTTP. La tasa de esa métrica indica cuántas se registraron por segundo. | — |
| `http_req_duration` | Tiempo de envío, espera de respuesta y recepción, en milisegundos. | **p95 < 500 ms** (`p(95)<500`) |
| `http_req_failed` | Proporción de peticiones que k6 clasifica como fallidas. | **< 1 %** (`rate<0.01`) |
| p90 y p95 | Valores de latencia dentro de los cuales terminó aproximadamente el 90 % y el 95 % de las peticiones, respectivamente. | — |

## Resultados reales

| Métrica | Smoke Test 1 | Smoke Test 2 | Smoke Test 3 |
| --- | ---: | ---: | ---: |
| Usuarios virtuales | 3 | 3 | 6 |
| Peticiones HTTP | 9 | 9 | 15 |
| Tiempo mínimo | 117.86 ms | 106.01 ms | 138.31 ms |
| Tiempo promedio | 278.84 ms | 264.13 ms | 201.36 ms |
| Mediana | 226.70 ms | 206.01 ms | 169.54 ms |
| Tiempo máximo | 624.21 ms | 499.14 ms | 374.74 ms |
| p90 | 457.19 ms | 494.34 ms | 328.16 ms |
| p95 | 540.70 ms | 496.74 ms | 351.67 ms |
| Peticiones por segundo | 1.716 | 1.760 | 2.943 |
| Validaciones exitosas | 100 % | 100 % | 100 % |
| Errores HTTP | 0 % | 0 % | 0 % |
| Iteraciones | 3 | 3 | 6 |
| Duración | 5.2 s | 5.1 s | 5.1 s |
| Criterios aprobados | 2/3 | 3/3 | 3/3 |

El Smoke Test 1 superó el límite de p95 y no generó un HTML. Los Smoke Tests 2 y 3 cumplieron los tres criterios. La tabla conserva las cifras registradas para las tres ejecuciones. Los HTML incrustaron tasas de `http_reqs` de 1.7586 y 2.9397 peticiones por segundo, respectivamente.

Estas pruebas comprueban el comportamiento de las operaciones de lectura bajo una carga pequeña. La capacidad máxima del sistema sigue sin determinarse.

### Reportes HTML

| Prueba | Exportación original (local) | Copia preparada para compartir |
| --- | --- | --- |
| Smoke Test 2 | [Tres usuarios](reporte-smoke-web.html) | [Reporte de tres usuarios](publicacion/reporte-smoke-web.html) |
| Smoke Test 3 | [Seis usuarios](reporte-6-usuarios-web.html) | [Reporte de seis usuarios](publicacion/reporte-6-usuarios-web.html) |

Los originales se conservan en el equipo que tiene las exportaciones y están excluidos de Git porque sus datos comprimidos incluyen una ruta local con el nombre de usuario del sistema. Las copias de `publicacion/` guardan solo el nombre del script en ese campo y conservan las métricas de las exportaciones.

### GitHub Pages

El [índice de evidencias](publicacion/index.html) y las dos copias HTML forman el sitio. Una vez que el workflow esté en `main`, selecciona **GitHub Actions** en **Settings → Pages → Build and deployment → Source**. En **Actions → Publicar evidencias k6**, selecciona `main` en **Run workflow** y ejecútalo. El artefacto contiene únicamente los tres HTML revisados. [Configuración de la fuente de publicación](https://docs.github.com/en/pages/getting-started-with-github-pages/configuring-a-publishing-source-for-your-github-pages-site)

## Colección de Postman

La [guía de Postman del proyecto](../README.md#postman) enlaza la colección de los módulos clínicos y explica los ajustes necesarios para ejecutarla.
