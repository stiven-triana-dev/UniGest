# UniGest — Sistema de gestión académica

![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1.1-6DB33F)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-18-336791)
[![Demo](https://img.shields.io/badge/demo-en%20l%C3%ADnea-1E3A34)](https://unigest-d9zx.onrender.com)
[![API](https://img.shields.io/badge/API-Swagger-85EA2D)](https://unigest-d9zx.onrender.com/swagger-ui.html)
[![CI](https://github.com/stiven-triana-dev/UniGest/actions/workflows/tests.yml/badge.svg)](https://github.com/stiven-triana-dev/UniGest/actions)

UniGest es una aplicación web para manejar la parte académica de una universidad. Tiene tres espacios, uno por rol: **administración**, **docentes** y **estudiantes**. Con ella se gestionan matrículas, grupos, evaluaciones, calificaciones y boletines, y cada persona solo ve lo que le corresponde.

La hice para aprender Java y Spring Boot con un problema que conozco de cerca como estudiante: cómo se calculan las notas, quién puede verlas y cuándo.

**Versión** `0.11.0` · **238 pruebas** · **CI** con GitHub Actions, Java 21 y PostgreSQL 18

## Pruébalo

**[unigest-d9zx.onrender.com](https://unigest-d9zx.onrender.com)**: en la pantalla de inicio de sesión eliges una cuenta y entras con un clic.

| Rol | Correo | Qué puedes probar |
| --- | --- | --- |
| Administración | `admin@demo.test` | Estudiantes, docentes, grupos, matrículas, evaluaciones, notas y reportes |
| Docente | `docente@demo.test` | Sus grupos, el plan de evaluación y el libro de notas |
| Estudiante | `estudiante@demo.test` | Su boletín por periodo, con notas publicadas y definitivas |

La contraseña de las tres es `Demo-UniGest-2026`. Los datos son ficticios, se reinician cada vez que el servicio arranca y las cuentas de prueba no se pueden modificar. Como está en el plan gratis de Render, la primera visita puede tardar cerca de un minuto.

La API está documentada en [Swagger](https://unigest-d9zx.onrender.com/swagger-ui.html), agrupada por módulo. Para probar las rutas protegidas, primero inicia sesión en la demo.

| Panel de administración | Grupos |
| --- | --- |
| ![Panel de administración](docs/img/panel.png) | ![Grupos](docs/img/grupos.png) |

| Portal docente | Boletín del estudiante |
| --- | --- |
| ![Portal docente](docs/img/portal-docente.png) | ![Boletín del estudiante](docs/img/boletin.png) |

| Documentación de la API |
| --- |
| ![Documentación de la API con Swagger](docs/img/swagger.png) |

## Qué hace

| Rol | Qué puede hacer |
| --- | --- |
| **Administrador** | Gestiona estudiantes, docentes, programas, asignaturas, periodos, grupos y matrículas; consulta evaluaciones, notas y reportes; entrega claves temporales. |
| **Docente** | Ve sus grupos, crea y publica evaluaciones, registra notas y ve los resultados. |
| **Estudiante** | Ve sus periodos, asignaturas, notas publicadas y boletines, y puede imprimir o guardar el boletín en PDF. |

También calcula la nota definitiva y, en materias que siguen en curso, la nota que le falta al estudiante para aprobar. Guarda el historial de correcciones de cada nota, desactiva cuentas sin borrarlas y exporta reportes a CSV. Los listados de estudiantes, docentes y grupos llegan por páginas desde la API, con buscador y filtros (programa, período y estado del grupo).

## Tecnologías y por qué

| Tecnología | Para qué | Por qué la elegí |
| --- | --- | --- |
| **Java 21 + Spring Boot 4.1.1** | La API y la lógica | Muchas ofertas de backend piden Java y Spring, y Spring resuelve seguridad, datos y validación con piezas que se integran entre sí. |
| **Spring Data JPA** | Hablar con la base | Las consultas comunes salen del nombre del método y las especiales se escriben aparte. |
| **PostgreSQL 18** | Los datos | Base relacional gratuita, la misma que uso en mis otros proyectos. En producción está en Neon. |
| **Flyway** | Crear y cambiar las tablas | Cada cambio es una migración numerada (V1 a V5) que queda en el repositorio, igual en mi equipo y en el servidor. |
| **Spring Security** | Sesiones, roles y CSRF | Protege cada ruta por rol y trae CSRF y BCrypt sin escribirlos yo. |
| **springdoc + Swagger UI** | Documentar la API | Genera la documentación desde los controladores, así no se desactualiza. |
| **HTML, CSS y JavaScript sin frameworks** | Las pantallas | Quería concentrarme en el backend y entender bien cómo el navegador llama a la API. |
| **JUnit 5, Mockito y Spring Boot Test** | Pruebas | Mockito prueba los servicios sin base; las pruebas de integración usan PostgreSQL de verdad. |
| **JaCoCo** | Cobertura de código | Es la herramienta estándar en Java y se integra con Maven: el informe y el mínimo corren con `mvn test`. |
| **Docker Compose** | Levantar la base y la aplicación juntas | Con un solo comando se tiene todo corriendo, sin instalar Java ni PostgreSQL. |
| **GitHub Actions** | Correr las pruebas en cada cambio | Gratis, con su propio PostgreSQL 18. |
| **Docker + Render + Neon** | Publicarlo | Planes gratis; el Dockerfile ajusta la memoria de Java a los 512 MB de Render. |

## Cómo está organizado

```mermaid
flowchart LR
    N["Navegador<br/>panel y portales"] -->|HTTPS + sesión + CSRF| S["Spring Security<br/>roles ADMIN, DOCENTE, ESTUDIANTE"]
    S --> C["Controladores REST"]
    C --> SV["Servicios<br/>reglas de notas, cupos y permisos"]
    SV --> R["Repositorios JPA"]
    R --> DB[("PostgreSQL<br/>migraciones Flyway")]
    GH["GitHub Actions<br/>238 pruebas + Docker"] -.-> RD["Render<br/>contenedor Docker"]
    RD -.-> NE[("Neon<br/>PostgreSQL en la nube")]
    QA["VisagQA<br/>lunes a viernes"] -.-> RD
```

El código está agrupado **por módulo** (estudiante, docente, grupo, matrícula, calificación, evaluación, reporte, usuario, portal…). Cada módulo tiene la misma forma:

`Controller` (recibe y responde) → `Service` (reglas de negocio) → `Repository` (JPA) → `Entity`, con objetos `Request` / `Response` para lo que entra y sale.

```text
UniGest/
├── .github/workflows/tests.yml      Integración continua
├── docs/                            Documentación técnica
├── scripts/                         Arranque y pruebas en Windows (PowerShell)
├── src/main/java/com/unigest/       API, lógica y seguridad
├── src/main/resources/
│   ├── db/migration/                Migraciones Flyway V1–V5
│   ├── static/panel/                Panel de administración
│   ├── static/portal/               Portales docente y estudiante
│   └── application.yml
├── src/test/java/com/unigest/       Pruebas
└── pom.xml
```

## Seguridad

- Inicio de sesión con Spring Security y sesiones HTTP que vencen a los 30 minutos sin uso.
- Tres roles: `ADMIN`, `DOCENTE` y `ESTUDIANTE`. Además de proteger la ruta, el servicio revisa que un docente solo vea sus grupos y un estudiante solo sus notas publicadas.
- Contraseñas con BCrypt. Quien recibe una clave temporal debe cambiarla antes de ver datos académicos.
- **Límite de intentos:** 10 contraseñas equivocadas por cuenta y 50 en total desde la misma red cada 15 minutos. Entrar bien no gasta intentos. No bloqueo la cuenta para todo el mundo, porque entonces cualquiera podría dejar por fuera a otra persona. La contraseña actual, al cambiarla, también tiene 10 intentos.
- **Sesiones que se cierran solas:** si cambia la contraseña, se emite una clave temporal, se desactiva la cuenta o cambia el correo, las sesiones abiertas dejan de servir. Quien cambia su propia contraseña conserva la suya.
- CSRF activado y cookies `HttpOnly` y `SameSite=Lax`. En la demo publicada, la cookie además es `Secure` (`SESSION_COOKIE_SECURE=true`) y todo va por HTTPS.
- En local escucha solo en `127.0.0.1`; en Docker escucha en todas las interfaces para que Render pueda llegar.
- Los errores no muestran mensajes internos ni trazas.
- Swagger es público, pero no abre los datos: cada ruta sigue pidiendo sesión y rol. Se apaga con `API_DOCS=false`.

## Correrlo en tu computador

**Con Docker, un solo comando**

```bash
git clone https://github.com/stiven-triana-dev/UniGest.git
cd UniGest
docker compose up --build
```

Levanta PostgreSQL 18 y UniGest en modo demo. Abre <http://localhost:8080/panel/index.html> y entra con las cuentas de prueba. La contraseña de la base que está en `docker-compose.yml` solo sirve dentro de tu equipo. `docker compose down -v` lo apaga y borra la base.

**Sin Docker**

Necesitas **Java 21**, **PostgreSQL 18** y **Maven 3.9+**.

```bash
git clone https://github.com/stiven-triana-dev/UniGest.git
cd UniGest
```

Crea la base (`CREATE DATABASE unigest;`). Flyway crea las tablas y carga un catálogo de datos ficticios al arrancar.

La conexión se lee de variables de entorno, nunca del código:

```bash
export DB_URL="jdbc:postgresql://localhost:5432/unigest"
export DB_USER="postgres"
export DB_PASSWORD="tu_contraseña"
export UNIGEST_ADMIN_EMAIL="admin@example.test"
export UNIGEST_ADMIN_PASSWORD="una-clave-de-minimo-12-caracteres"
mvn spring-boot:run
```

En PowerShell es igual, con `$env:DB_URL = "..."`. El administrador inicial solo se crea si no existe y nunca reemplaza la contraseña de uno existente. En Windows también están `scripts/Iniciar-UniGest.ps1` y `scripts/Probar-UniGest.ps1`, que piden la contraseña sin mostrarla.

Luego abre el panel en <http://localhost:8080/panel/index.html> y los portales en <http://localhost:8080/portal/index.html>.

**Modo demo y Docker**

- `UNIGEST_DEMO=true` carga los datos de `src/main/resources/demo/datos-demo.sql` y crea las tres cuentas de prueba. **Vacía las tablas académicas**: úsalo solo en una base para la demo.
- El `Dockerfile` compila con Maven y corre con Java 21. Variables: `DB_URL` (`jdbc:postgresql://HOST/BASE?sslmode=require`), `DB_USER`, `DB_PASSWORD` y, para la demo, `UNIGEST_DEMO=true`. En Render el límite de intentos usa la IP que informa Cloudflare; en otro servicio, `ENCABEZADO_IP_CLIENTE` dice en qué encabezado llega la IP real, y solo se debe poner si el intermediario siempre lo reemplaza.

## Pruebas

```bash
mvn clean test
```

**238 pruebas** con JUnit 5, Mockito y MockMvc: cálculo de notas (incluidos los extremos de la escala, las ponderaciones que no suman 100 % y el redondeo), corrección de notas con su motivo e historial, grupos (cupos de 1 a 1000, códigos, asignaturas y períodos inactivos o cerrados, no reabrir un grupo cerrado), evaluaciones (no pasar de 100 %, no editar una publicada), boletines y reportes, la cuenta de administrador inicial, matrículas y cupos, servicios, **permisos por rol** (un estudiante recibe `403` en rutas de administración), **ataques de seguridad** (`SeguridadIntegracionTest`: adivinar claves, sesiones viejas, grupos y notas de otros, notas sin publicar), páginas y filtros de los listados (un tamaño de página de 51 o un estado que no existe reciben `400`) e integración con PostgreSQL. GitHub Actions las corre en cada `push` y cada pull request.

En el mismo flujo, un segundo trabajo levanta todo con `docker compose`, espera a que la API responda, entra con la cuenta de administración de la demo y pide una página de docentes.

**Cobertura (medida con JaCoCo el 21 de diciembre de 2026): 88,2 % de las líneas, 85,8 % de las ramas y 82,3 % de los métodos.** Si baja de 81 %, 80 % o 73 %, `mvn test` falla. El 12 de diciembre las ramas estaban en 58,3 %: miré en el informe qué caminos de error no tenían prueba (notas, grupos, reportes, evaluaciones y el administrador inicial) y escribí 65 pruebas para esas reglas. Para comprobar que sirven, rompí a propósito cinco reglas (corregir una nota sin motivo, un cupo de más de 1000, una clave de administrador corta, el orden de las materias y la suma de ponderaciones al editar) y cada una hizo fallar al menos una prueba.

Además, [VisagQA](https://github.com/stiven-triana-dev/VisagQA) prueba la demo publicada desde afuera, con Playwright y Postman, de lunes a viernes.

## Lo que aprendí

1. **Para qué sirve cada capa.** El controlador solo recibe y responde, la regla vive en el servicio y el repositorio habla con la base. Las reglas que más me costaron fueron las de las notas: un promedio solo es definitivo si todas las evaluaciones están completas, y nadie se puede matricular en un grupo lleno.
2. **La base de datos también es código.** Con Flyway cada cambio es una migración numerada y, una vez aplicada, no se edita: Flyway compara cada archivo y la aplicación no arranca si alguno cambió.
3. **Proteger la ruta no basta.** Dentro del servicio vuelvo a revisar a quién pertenece el dato, y las pruebas lo comprueban.
4. **Pruebas que no dependen de lo que hay en la base.** Cada prueba de integración crea sus propios datos dentro de una transacción que se deshace al terminar.
5. **Publicar gratis tiene sus reglas.** Hay que medir la memoria, el tiempo de arranque y las conexiones abiertas, porque el plan gratis no perdona.
6. **Un dato escrito a mano en varios lugares se desactualiza.** La versión ahora sale de un solo sitio, el `pom.xml`.
7. **Los scripts que editan muchos archivos deben filtrar por tipo.** Un script mío dañó una imagen por tratarla como texto.
8. **Paginar no es solo cortar la lista.** Si traigo los datos relacionados en la misma consulta (`join fetch`), tengo que escribir aparte la consulta que cuenta el total. Y para los filtros opcionales de texto uso `''` en vez de `null`, porque PostgreSQL no sabe de qué tipo es un `null` dentro de la consulta.
9. **Medir en las condiciones reales, no suponer.** Arranqué la imagen en GitHub Actions con 0,1 CPU, igual que Render, y anoté cuánto tarda cada fase. Así vi que la caché de arranque que creía tener nunca se usaba, y que quitar Flyway, Swagger o los datos de la demo solo ahorraba 2 o 3 segundos cada uno.
10. **Las pruebas de los caminos de error encuentran errores de verdad.** Al probar el orden del boletín apareció que «Redes» salía antes que «Álgebra»: el orden sin mayúsculas de Java compara códigos de letra, y la «Á» va después de la «z». Lo cambié por el orden alfabético del español (`Collator`), que trata «á» como «a».
11. **Una sesión es una copia de los permisos, no los permisos.** Spring guarda quién eres al entrar y no vuelve a preguntar. Por eso, cambiar la contraseña no sacaba a quien ya estaba adentro. Lo descubrí escribiendo los ataques como pruebas y corriéndolos antes de corregir nada; los que no funcionaron se quedaron como pruebas de que esa protección existe.

## Problemas que tuve y cómo los resolví

| Problema | Por qué pasaba | Cómo lo resolví |
| --- | --- | --- |
| Las primeras pruebas de integración eran frágiles. | Dependían de identificadores fijos en la base. | Cada prueba crea sus datos en una transacción que se deshace al terminar. |
| Java se pasaba de los 512 MB del plan gratis de Render. | Java toma memoria según la máquina, no según el plan. | Limité la memoria en el `Dockerfile` (`MaxRAMPercentage`, `SerialGC`, pila más pequeña). |
| Tardaba unos 16 segundos en arrancar con un solo núcleo. | Con poca CPU, Spring y el compilador de Java tardan mucho al inicio. | CDS, el compilador C1 y la inicialización perezosa de Spring: bajó a unos 4,5 segundos en mi prueba local con un núcleo. |
| La base de Neon nunca se suspendía. | El pool de conexiones dejaba conexiones abiertas. | Configuré el pool para que cierre las conexiones que no se usan. |
| La visita periódica de cron-job.org falló toda una mañana con «salida demasiado grande». | Mientras dormía, Render respondía su página de «despertando» en HTML. | Pedir la respuesta en JSON; así Render espera a que la aplicación arranque. |
| El logo no se veía (lo encontró VisagQA). | Mi script para quitar comentarios abrió el PNG como texto y lo dañó: sus primeros bytes pasaron de `89 50 4E 47` a `EF BF BD`. | Lo recuperé del historial de git y revisé los archivos binarios de todos mis proyectos: era el único dañado. |
| La demo pública decía «Entorno local de desarrollo» (lo encontró VisagQA). | Eran los textos iniciales y solo cambiaban cuando la página confirmaba el modo demo. | Arranca con textos neutros y solo dice «Entorno local» cuando de verdad lo es. |
| Con una contraseña equivocada decía «La sesión no es válida o ha expirado» (lo encontró VisagQA). | Todos los errores 401 compartían ese mensaje. | En el inicio de sesión ahora dice «El correo o la contraseña no son correctos.». |
| La ruta de estado decía versión 0.3.0, pero el proyecto va en la 0.11.0 (lo encontró VisagQA con Postman). | La versión estaba escrita a mano en cuatro lugares. | Se lee del `pom.xml` al compilar con `build-info` de Spring Boot, y una prueba lo verifica. |
| Al paginar docentes y grupos, las listas para elegir docente o grupo (al crear un grupo, matricular o ver reportes) se habrían quedado con solo 10. | Usaban la misma ruta que la tabla. | Una función del panel recorre todas las páginas de 50 en 50 para esas listas; la tabla sí pide una página a la vez. |
| Mi prueba de integración falló con «column "id" does not exist». | La tabla `docentes` usa `usuario_id` como llave, no una columna `id`. | La prueba usa el id del usuario, igual que el resto del sistema. |
| La comprobación de Docker que escribí pedía `/panel/` y recibía `404`. | Spring sirve `index.html` solo si se pide el archivo. | La comprobación pide `/panel/index.html`, como los enlaces del README. |
| La demo en Render tardaba unos 70 segundos en despertar. | La caché CDS se creaba abriendo `unigest.jar` desde su carpeta y la aplicación arrancaba con `/app/app/unigest.jar`. Java exige la misma ruta, así que la descartaba, y `-Xlog:cds=off` escondía el aviso. | La aplicación arranca desde la misma carpeta y con la misma ruta, y quité `-Xlog:cds=off` para que el aviso se vea si vuelve a pasar. En GitHub Actions con 0,1 CPU el arranque bajó de 80 a 55 segundos, pero en Render siguió igual (entre 53 y 68 segundos antes y después, según sus registros): allí lo lento no es cargar las clases. |
| El boletín y la lista de estudiantes ponían al final lo que empieza con tilde: «Redes» antes que «Álgebra», «Beatriz» antes que «Álvaro». | Ordenaba con `String.CASE_INSENSITIVE_ORDER`, que compara el código de cada letra; la «Á» queda después de la «z». | Uso `Collator` con el español de Colombia y fuerza `PRIMARY`, que ignora tildes y mayúsculas. Una prueba con «Álgebra», «álgebra» y «redes» lo vigila. |
| Se podían probar contraseñas sin ningún límite. | Spring Security no trae ese límite: hay que escribirlo. | Un filtro cuenta solo los fallos, por cuenta y por red. En Render usa la IP real que manda Cloudflare; la había contado mal en otro proyecto y allí el límite no servía. |
| Cambiar la contraseña, emitir una clave temporal o desactivar la cuenta no cerraba las sesiones abiertas. | La sesión guardaba los datos del momento de entrar y nadie los volvía a comparar. | Cada petición a la API compara la sesión con la cuenta actual; si algo cambió, la cierra. |
| Una sesión vieja podía mostrar el boletín de otra persona. | La sesión reconocía a la persona por su correo. Si administración le cambiaba el correo y se lo daba a otro estudiante, la sesión anterior pasaba a ser la de él. | La sesión también guarda el número de la cuenta y se cierra si no coincide. |

## Autor

**Stiven** — Estudiante de Ingeniería de Sistemas · San Gil, Colombia
[GitHub](https://github.com/stiven-triana-dev) · [Portafolio](https://stiven-triana-dev.github.io)
