# Plan del reto técnico: gestión de pedidos Liverpool

Este documento cierra la planeación del examen técnico backend: qué solución recomiendo a largo plazo, cómo se cubre cada requisito y en qué orden se construye. Las decisiones salieron de tres rondas de preguntas y viven en los [ADRs](adr/) y en el [glosario](../GLOSSARY.md); aquí solo se resumen y se enlazan.

**Estado al 4 de diciembre de 2026:** Fases 1 a 5 cerradas, salvo las capturas de la Fase 1 y la protección de `main`. Fase 6 casi cerrada: la demo ya corre en AWS y responde por HTTPS, con certificado de Let's Encrypt. Atlas Free responde los 15 casos de §6 igual que atlas-local. La cuenta, ya en el plan de pago, tiene las dos alertas de Budgets, los dos parámetros y el stack `CustomerOrders`, que `cdk deploy` creó desde cero. El primer despliegue desde GitHub Actions no pudo tomar el rol, porque el repo firma sus tokens con el sub inmutable de OIDC; con el stack corregido, el job repetido desplegó. Falta comprobar que un merge a `main` despliega solo, que la instancia sincroniza cada 5 minutos y que la URL responde con la API key.

## 1. La solución recomendada a largo plazo

Para producción recomiendo un **monolito modular hexagonal**: un solo servicio desplegable con tres módulos (Clientes, Pedidos y Búsqueda). Cada módulo es dueño de sus datos, el núcleo no depende de Spring y ArchUnit verifica los límites en cada build ([ADR-0002](adr/0002-monolito-modular-hexagonal.md)). Los pedidos no se consultan en vivo: el servicio mantiene una copia de solo lectura alimentada por el sistema de pedidos ([ADR-0001](adr/0001-pedidos-desde-copia-local.md)), y la búsqueda flexible corre sobre MongoDB Search en la misma base ([ADR-0007](adr/0007-mongodb-search-para-busqueda-flexible.md)).

Por qué esta forma y no otra:

- **Sin microservicios desde el día uno.** Tres módulos con límites verificados dan la misma separación con un solo despliegue, una sola base y sin llamadas de red entre ellos. Búsqueda ya guarda su propia proyección ([ADR-0014](adr/0014-busqueda-con-proyeccion-propia.md)), así que es la primera candidata a separarse si su carga crece.
- **Sin consultar el sistema de pedidos en vivo.** Filtra por subcadena, responde 404 cuando no encuentra nada, trae referencias rotas y no tolera acentos ni errores.
- **Sin un motor de búsqueda aparte.** MongoDB Search vive en la base que el examen ya exige y, desde junio de 2026, también corre en MongoDB Community. La normalización vive en el dominio, así que cambiar de motor no obliga a reescribir las reglas ([ADR-0010](adr/0010-normalizacion-del-texto-en-el-dominio.md)).

Lo que se construye para el examen es esa misma arquitectura. Entre el examen y producción solo cambian adaptadores y configuración:

| Pieza | Examen | Producción |
|---|---|---|
| Origen de los pedidos | Sincronización programada desde mockapi, más una copia JSON para demos | Eventos del sistema de pedidos (Kafka o SQS) con un consumidor idempotente que respeta el orden por versión |
| Autenticación | API key en `X-API-Key` | OAuth2 Resource Server con JWT del proveedor de identidad corporativo, detrás de un API gateway con rate limiting |
| Base de datos | Atlas Free con acceso abierto por IP | Cluster dedicado con red privada, respaldos continuos y restauración a un punto en el tiempo |
| Cómputo | Una EC2 t4g.small con Docker Compose | Amazon ECS en Fargate con varias tareas detrás de un balanceador, o EKS si la empresa ya opera Kubernetes |
| Infraestructura | Un stack de CDK en Java que quien administra la cuenta despliega desde su máquina | El mismo código de CDK, desplegado por un pipeline que muestra el `cdk diff` en cada PR |
| Stack | Java 21 y Spring Boot 3.5 | Java 25 y Spring Boot 4 |
| Observabilidad | Actuator, Prometheus y logs ECS | Además, trazas OTLP, SLOs y alertas por retraso de la sincronización |

## 2. Qué pide el examen y dónde se cubre

| Requisito del examen | Cómo se cubre | Dónde |
|---|---|---|
| Tres APIs CRUD: cliente, datos de entrega y datos del pedido | Clientes y direcciones de envío con CRUD completo. Pedidos de solo lectura: pertenecen al sistema de pedidos y el examen pide consultarlos de ahí | [ADR-0001](adr/0001-pedidos-desde-copia-local.md) |
| Actividad 1: crear, consultar y actualizar clientes en MongoDB | `POST`, `GET` y `PUT` en `/api/v1/customers`, más un `DELETE` definitivo | §5, [ADR-0009](adr/0009-borrado-definitivo-de-clientes.md) |
| Actividad 1: `userId` vinculado al de `/pedidos` | El cliente se identifica con el `userId` del sistema de pedidos | [ADR-0004](adr/0004-identificador-de-cliente-del-sistema-de-pedidos.md) |
| Actividad 1: campo `orders` con los `orderRef` | Lista guardada que se recalcula en cada sincronización y al crear el cliente | §4, [ADR-0014](adr/0014-busqueda-con-proyeccion-propia.md) |
| Datos del pedido: `itemId`, cantidad, canal de venta y fecha estimada de entrega | `GET /api/v1/orders/{orderRef}` los arma con `/pedidos` y `/items` | §5, [ADR-0005](adr/0005-contrato-con-nombres-del-examen.md) |
| Actividad 2: filtrar pedidos por `orderRef`, `orderStatus` y `storeName`, y artículos por `displayName` | `GET /api/v1/orders/search` y `GET /api/v1/items/search` | §6, [ADR-0007](adr/0007-mongodb-search-para-busqueda-flexible.md) |
| Actividad 2: type ahead que ignore comas, acentos, mayúsculas y errores mínimos | Autocompletado, normalización en el dominio y fuzzy en el texto libre | §6, [ADR-0010](adr/0010-normalizacion-del-texto-en-el-dominio.md), [ADR-0011](adr/0011-tolerancia-a-errores-solo-en-texto-libre.md) |
| Actividad 3: documentar el API | `openapi.yaml` escrito primero y publicado con Swagger UI | [ADR-0008](adr/0008-api-first-con-openapi.md) |
| Actividad 4 y entregable 1: git, GitHub y URL del repo | Repo público con PRs y CI | §7 |
| Entregable 2: conexión a la base o instrucciones locales con datos de prueba | `docker compose up` con el perfil `demo`, y un usuario de solo lectura en Atlas | §9 |
| Entregable 3: video y capturas, del diseño de alto nivel a la lógica y la demo | Guion de 10 a 12 minutos | §10 |
| Java 8+ y Spring Boot | Java 21 y Spring Boot 3.5 | [ADR-0006](adr/0006-java-21-y-spring-boot-3-5.md) |
| Pruebas unitarias (puntos extra) | Dos niveles, con 80% de cobertura en dominio y casos de uso | §7 |
| Documentación de código obligatoria | Javadoc en español que Checkstyle exige | §7 |
| No se admite el patrón MVC | Arquitectura hexagonal verificada por ArchUnit | [ADR-0002](adr/0002-monolito-modular-hexagonal.md), [ADR-0003](adr/0003-no-mvc-es-patron-no-libreria.md) |
| Buenas prácticas, patrones y arquitectura avanzada (puntos extra) | Puertos y adaptadores, capa anticorrupción, proyecciones, eventos entre módulos y patrones de resiliencia | §4 |
| Checkstyle | Reglas de Google que rompen el build | §7 |
| Despliegue en la nube (puntos extra) | EC2 en AWS con Docker, creada con CDK en Java, y Atlas Free | §9, [ADR-0015](adr/0015-ec2-con-docker-y-atlas-free.md), [ADR-0016](adr/0016-infraestructura-con-cdk-en-java.md) |

## 3. Decisiones registradas

- [ADR-0001](adr/0001-pedidos-desde-copia-local.md): los pedidos se leen de una copia local, nunca del sistema de pedidos en vivo.
- [ADR-0002](adr/0002-monolito-modular-hexagonal.md): monolito modular hexagonal con límites verificados por ArchUnit.
- [ADR-0003](adr/0003-no-mvc-es-patron-no-libreria.md): "No MVC" se refiere al patrón de arquitectura, no a la librería spring-webmvc; servlet con hilos virtuales.
- [ADR-0004](adr/0004-identificador-de-cliente-del-sistema-de-pedidos.md): el cliente se identifica con el identificador del sistema de pedidos.
- [ADR-0005](adr/0005-contrato-con-nombres-del-examen.md): el JSON conserva los nombres del examen; incluye la traducción fija del glosario al código.
- [ADR-0006](adr/0006-java-21-y-spring-boot-3-5.md): Java 21 y Spring Boot 3.5 en lugar de Java 25 y Spring Boot 4.
- [ADR-0007](adr/0007-mongodb-search-para-busqueda-flexible.md): MongoDB Search para la búsqueda flexible.
- [ADR-0008](adr/0008-api-first-con-openapi.md): el contrato del API se escribe primero.
- [ADR-0009](adr/0009-borrado-definitivo-de-clientes.md): borrar un cliente es definitivo.
- [ADR-0010](adr/0010-normalizacion-del-texto-en-el-dominio.md): el texto buscable se normaliza en el dominio, no con analizadores del índice.
- [ADR-0011](adr/0011-tolerancia-a-errores-solo-en-texto-libre.md): la tolerancia a errores de ortografía solo aplica al texto libre.
- [ADR-0012](adr/0012-api-key-en-todo-el-api.md): todo el API exige API key, lecturas incluidas.
- [ADR-0013](adr/0013-cloud-run-y-atlas-free.md): la demo en la nube corría en Cloud Run con Atlas Free; lo reemplaza el ADR-0015.
- [ADR-0014](adr/0014-busqueda-con-proyeccion-propia.md): Búsqueda guarda su propia copia de pedidos y artículos.
- [ADR-0015](adr/0015-ec2-con-docker-y-atlas-free.md): la demo en la nube corre en AWS, en una EC2 con Docker y Atlas Free.
- [ADR-0016](adr/0016-infraestructura-con-cdk-en-java.md): la infraestructura de AWS se crea con CDK en Java.

Convenciones sin ADR: el código va en inglés y la documentación y el Javadoc en español; el build es Maven con Checkstyle y JaCoCo.

## 4. Arquitectura

### Contexto

```mermaid
flowchart LR
    usuario(["Equipo de ventas y otros sistemas"])
    oms[("Sistema de pedidos (mockapi)")]
    db[("MongoDB Atlas")]
    subgraph app ["Servicio de gestión de pedidos (EC2 en AWS)"]
        clientes["Clientes"]
        pedidos["Pedidos"]
        busqueda["Búsqueda"]
    end
    usuario -->|"HTTPS con X-API-Key"| app
    pedidos -->|"lee por páginas cada 5 min"| oms
    app -->|"driver y $search"| db
```

### Módulos

| Módulo | Responsabilidad | Colecciones propias |
|---|---|---|
| Clientes (`customer`) | Clientes y direcciones de envío | `customers` |
| Pedidos (`order`) | Sincronización y copia de los pedidos | `orders`, `sync_runs`, `shedlock` |
| Búsqueda (`search`) | Búsqueda flexible de pedidos y artículos | `search_orders`, `search_items` |
| Compartido (`shared`) | `CustomerId`, `OrderNumber`, `SalesChannel`, Problem Details y seguridad | — |

Paquete base sugerido: `mx.com.liverpool.customerorders`. Cada módulo tiene `domain`, `application` (casos de uso, puertos de entrada y de salida, y eventos), `adapter.in.*`, `adapter.out.*` y `config`. La traducción de cada término del glosario al código está en [ADR-0005](adr/0005-contrato-con-nombres-del-examen.md).

Reglas entre módulos:

- Un módulo solo usa de otro sus puertos de entrada y sus eventos; nunca su dominio, sus adaptadores ni sus colecciones.
- Al terminar cada sincronización, Pedidos publica `OrdersSynchronized`: Clientes recalcula `orders` y Búsqueda reconstruye su proyección. Los oyentes corren en el mismo hilo, así que cuando la sincronización termina, `orders` y la proyección ya están al día. Si un oyente falla, el error se registra y no deshace lo demás.

### Datos

| Colección | Contenido | Índices |
|---|---|---|
| `customers` | Cliente con sus direcciones embebidas y `orders` | `_id` = `userId`; único sobre el correo en minúsculas |
| `orders` | Copia de cada pedido con sus artículos | `_id` = número de pedido; por `userId` y número de pedido |
| `sync_runs` | Resultado de cada sincronización | Por fecha de fin, que además los borra a los 30 días (TTL) |
| `search_orders` | Pedidos con campos normalizados | Índice de búsqueda `orders_search` |
| `search_items` | Un documento por artículo con detalle | Índice de búsqueda `items_search` |
| `shedlock` | Candados de ShedLock | — |

### Sincronización

```mermaid
sequenceDiagram
    participant D as Disparador
    participant P as Pedidos
    participant S as Sistema de pedidos
    participant M as MongoDB
    participant C as Clientes
    participant B as Búsqueda
    D->>P: sincronizar
    P->>M: tomar el candado de ShedLock
    P->>S: GET /pedidos y /items por páginas
    S-->>P: pedidos y artículos
    P->>P: traducir y validar en la capa anticorrupción
    P->>M: upsert y borrado de lo que ya no existe
    P->>C: OrdersSynchronized
    C->>M: recalcular orders de cada cliente
    P->>B: OrdersSynchronized
    B->>M: reconstruir search_orders y search_items
```

- **Disparadores:** al arrancar, cada 5 minutos y con `POST /api/v1/sync`, igual en local que en la nube ([ADR-0015](adr/0015-ec2-con-docker-y-atlas-free.md)). `POST /api/v1/sync` responde 409 si ya hay una corrida y 502 si el sistema de pedidos no respondió.
- **Origen:** mockapi por defecto. Con `ORDER_SYSTEM_SOURCE=json-copy`, la copia JSON del repositorio, sin red; las pruebas de integración la usan.
- **Descarga:** por páginas, con RestClient. Timeouts de 2 s para conectar y 5 s para leer, 3 reintentos con backoff y circuit breaker de Resilience4j. ShedLock evita que dos corridas se encimen.
- **Escritura:** upsert de lo que llegó y borrado de lo que ya no existe, solo si la descarga terminó completa. Si falla, queda la última copia buena.
- **`orders` de cada cliente:** se recalcula tras cada sincronización y al dar de alta a un cliente. Un cliente que se da de alta justo mientras corre una sincronización puede quedar con `orders` desfasado hasta la siguiente, a lo más 5 minutos; `GET /api/v1/customers/{userId}/orders` lee la copia y no tiene ese desfase.
- **Datos sucios**, en la capa anticorrupción:
  - el pedido se conserva y sus artículos inexistentes quedan sin detalle;
  - los espacios repetidos se vuelven uno;
  - un registro sin `orderRef` o sin `userId` se omite;
  - una fecha inválida queda en nulo;
  - cada caso se registra en los logs y en una métrica por motivo;
  - las erratas del origen (Breathe, cabellero, Celula) no se corrigen.

## 5. Contrato del API

Convenciones ([ADR-0008](adr/0008-api-first-con-openapi.md)): OpenAPI 3.0.3, la versión con mejor soporte en generadores y validadores; rutas bajo `/api/v1`; JSON en camelCase; fechas ISO-8601; errores como Problem Details (RFC 9457) con un código y la lista de campos inválidos; paginación con `page` y `size` (máximo 100); y propagación de `traceparent`. Todo `/api/v1/**` exige `X-API-Key` ([ADR-0012](adr/0012-api-key-en-todo-el-api.md)).

| Método y ruta | Qué hace |
|---|---|
| `POST /api/v1/customers` | Crea un cliente; 409 si el `userId` o el correo ya existen |
| `GET /api/v1/customers` | Lista paginada de clientes |
| `GET /api/v1/customers/{userId}` | Cliente con sus direcciones y `orders`, con `ETag` |
| `PUT /api/v1/customers/{userId}` | Actualiza; con `If-Match`, responde 412 si otro lo cambió antes |
| `DELETE /api/v1/customers/{userId}` | Borra al cliente y sus direcciones para siempre ([ADR-0009](adr/0009-borrado-definitivo-de-clientes.md)) |
| `POST` y `GET /api/v1/customers/{userId}/addresses` | Agrega una dirección o las lista |
| `GET`, `PUT` y `DELETE /api/v1/customers/{userId}/addresses/{addressId}` | Consulta, actualiza o borra una dirección |
| `GET /api/v1/orders/{orderRef}` | Pedido con canal, fecha estimada, tienda y artículos |
| `GET /api/v1/customers/{userId}/orders` | Pedidos de un cliente |
| `GET /api/v1/orders/search` | Búsqueda de pedidos por `orderRef`, `orderStatus` y `storeName` |
| `GET /api/v1/items/search` | Búsqueda de artículos por `displayName`, cada uno con su `orderRef` |
| `POST /api/v1/sync` | Sincroniza a demanda |

Los cambios a un cliente y a sus direcciones usan concurrencia optimista sobre la versión que expone el `ETag`. Con `If-Match`, un cambio sobre una versión vieja responde 412. Sin él, si otro cambio simultáneo se guardó primero, el servicio relee y reintenta hasta 3 veces, y después responde 503 con `Retry-After`.

Campos:

- **Cliente:** `userId` (obligatorio e inmutable), `firstName`, `paternalLastName`, `maternalLastName` (opcional), `email` (único sin distinguir mayúsculas), `addresses` y `orders`.
- **Dirección de envío:** `addressId`, `street`, `exteriorNumber`, `interiorNumber` (opcional), `neighborhood` (colonia), `postalCode` (5 dígitos), `municipality` (alcaldía o municipio), `city`, `state`, `references` (opcional) e `isDefault`. Un cliente tiene hasta 10. La primera queda como predeterminada, y si se borra la predeterminada, la más antigua de las restantes toma su lugar.
- **Pedido:** `orderRef`, `userId`, `salesChannel` (`online` o `physical`), `orderStatus` (la fecha estimada de entrega), `storeName` e `items`. Cada artículo trae `itemId`, `skuId`, `quantity`, `displayName`, `deliveryStatus` y `detailAvailable`.
- **Búsqueda:** texto de 2 a 100 caracteres; 10 resultados por defecto y 50 como máximo.

El contrato completo vive en [`openapi.yaml`](../src/main/resources/static/openapi.yaml): los campos que no vienen del examen, los códigos de error y ejemplos con los datos reales del sistema de pedidos.

## 6. Búsqueda flexible

- **Normalización** ([ADR-0010](adr/0010-normalizacion-del-texto-en-el-dominio.md)): una función pura del dominio pasa a minúsculas, quita acentos, apóstrofos y ´, convierte los demás signos en espacio y deja un solo espacio entre palabras. Se aplica igual a los datos y a la consulta.
- **Campos derivados:** cada texto buscable guarda su versión normalizada, para autocompletar por palabra (`edgeGram`) y para fuzzy, y una versión compacta sin espacios guardada entera: si es igual a la consulta compacta, la coincidencia es exacta, y si empieza con ella, es de prefijo (`wildcard`). El número de pedido, sin espacios ni guiones, y la fecha, en sus dos formatos, también se guardan enteros.
- **Estrategias por campo** ([ADR-0011](adr/0011-tolerancia-a-errores-solo-en-texto-libre.md)):

| Campo | Estrategias |
|---|---|
| Número de pedido (`orderRef`) | Prefijo del número sin espacios ni guiones; sin fuzzy |
| Fecha estimada de entrega (`orderStatus`) | Prefijo en ISO (`2025-12-06`) o en dd/mm/aaaa (`06/12/2025`); sin fuzzy |
| Tienda (`storeName`) | Prefijo por palabra, prefijo en el texto compacto y fuzzy de 1 error con la primera letra fija |
| Nombre del artículo (`displayName`) | Las mismas que la tienda |

- **Combinación:** si llegan varios parámetros, deben cumplirse todos; dentro de cada uno basta con una estrategia. Cada parámetro suma un puntaje fijo según cómo coincidió: 100 si es exacta, 10 si es de prefijo y 1 si es aproximada. Así salen primero las coincidencias exactas, luego las de prefijo y al final las aproximadas; los empates se ordenan por número de pedido como texto y, entre artículos del mismo pedido, por código de artículo.
- **Índices:** `orders_search` sobre `search_orders` e `items_search` sobre `search_items`, 2 de los 3 que permite Atlas Free. Las definiciones viven en JSON versionado; la app las crea al arrancar, las actualiza si su definición cambió y espera a que estén consultables.
- **Proyección** ([ADR-0014](adr/0014-busqueda-con-proyeccion-propia.md)): tras cada sincronización, Búsqueda pide los pedidos a Pedidos, escribe solo los documentos que cambiaron y borra los que ya no están. Los artículos sin detalle no entran, porque no tienen nombre.
- **Métricas:** el timer `search.queries` mide cada búsqueda por tipo (`orders` o `items`) y por resultado (`results`, `empty` o `failure`).

Casos de aceptación con los datos reales del sistema de pedidos, con el resultado esperado en el orden en que sale. Son las pruebas de integración de la búsqueda (`SearchIT`) y, a la vez, el guion de la demo:

| Búsqueda | Resultado esperado | Qué demuestra |
|---|---|---|
| `displayName=levis` | Playera cabellero Levi´s y Pantalón Levi´s | El ´ no parte la palabra |
| `displayName=playstation` | Play Station 5 | Texto compacto |
| `displayName=caballero` | Playera cabellero Levi´s | Fuzzy de 1 error |
| `displayName=celular` | Celula iPhone 14 | Fuzzy de 1 error |
| `displayName=breath` | Zelda: Breathe of the Wild | Prefijo por palabra |
| `displayName=pantalon,` | Pantalón Levi´s | Acentos y comas |
| `storeName=angelopolis` | 20251208711600070401 | Acentos |
| `storeName=santa fe` | 3010091676 y 30100916760987 | Mayúsculas y doble espacio |
| `storeName=monterey` | 301009163489 y 632005897 | Fuzzy en la tienda |
| `storeName=monterrey` y `orderStatus=2025-12` | Solo 301009163489 | Los filtros se combinan |
| `orderRef=3010091676` | 3010091676 primero, luego 30100916760987 | Exacta antes que prefijo |
| `orderRef=2025120871170` | Solo 20251208711700070401 | Sin fuzzy en el número de pedido |
| `orderStatus=2025-12` | Los 5 pedidos de diciembre de 2025 | Prefijo ISO |
| `orderStatus=06/12` | 301009163489, 3010091676 y 30100916760987 | Prefijo dd/mm |
| `orderStatus=2025-12-07` | Ninguno | Sin fuzzy en fechas |

## 7. Calidad y flujo de trabajo

### Pruebas

- **`./mvnw test`, sin Docker.** Aquí se mide el 80% de JaCoCo en `domain` y `application`.
  - Dominio y casos de uso con fakes en memoria de los puertos, sin Mockito en el núcleo.
  - Normalización y datos sucios con pruebas parametrizadas sacadas de los datos reales.
  - Reglas de ArchUnit.
  - `@WebMvcTest` que valida peticiones y respuestas contra `openapi.yaml`.
- **`./mvnw verify`, con Docker** (Failsafe, clases `*IT`).
  - Repositorios y `$search` contra `mongodb-atlas-local` con Testcontainers, esperando a que cada índice esté consultable.
  - El cliente del sistema de pedidos contra WireMock, imitando sus rarezas: filtro por subcadena, 404 sin resultados, paginación y timeouts.
  - Los casos de aceptación de la búsqueda (§6).
  - Un `@SpringBootTest` de punta a punta.
- Testcontainers va en la versión que administra Boot 3.5, la 1.21.x ([ADR-0006](adr/0006-java-21-y-spring-boot-3-5.md)). Mutation testing con PIT, después del examen.

### Estilo y documentación

- Checkstyle 14.5.0 dentro de maven-checkstyle-plugin 3.6.0, con las reglas de Google y `violationSeverity=warning`, para que las advertencias rompan el build. El código generado de OpenAPI queda fuera de Checkstyle y de la cobertura.
- Javadoc en español en cada tipo y método público, y un `package-info.java` por paquete que explica su papel en el hexágono. CI genera el Javadoc con doclint para detectar documentación rota.
- Los comentarios dentro de un método solo explican el porqué.

### Reglas de ArchUnit

- `domain` y `application` no dependen de Spring, de `adapter` ni de `config`.
- Un módulo solo usa de otro sus puertos de entrada y sus eventos, además de `shared`.
- Los adaptadores no se usan entre sí, salvo la base web de `shared` (Problem Details y códigos de error), y los adaptadores web solo llaman puertos de entrada.
- Solo los adaptadores web usan las interfaces y los DTOs generados del contrato.
- No hay ciclos entre módulos.

### Git y CI

- Repo público en GitHub, con `main` protegida por checks obligatorios. No se exige revisión, porque hay un solo autor.
- PRs cortos por funcionalidad y Conventional Commits. `.env` queda ignorado desde el primer commit.
- GitHub Actions corre `./mvnw verify` en cada PR (los runners de Ubuntu ya traen Docker) y despliega al hacer merge a `main` (§9).
- Dependabot para Maven, Actions y Docker. CodeQL y escaneo de secretos, gratuitos en repos públicos.

## 8. Seguridad y observabilidad

### Seguridad

- API key en `X-API-Key` para todo `/api/v1/**`, con Spring Security y comparación en tiempo constante. Quedan abiertos Swagger UI, el contrato y `/actuator/health` ([ADR-0012](adr/0012-api-key-en-todo-el-api.md)).
- La clave sale de una variable de entorno: `.env.example` trae una de demo para uso local, y la de la nube va en el mensaje de entrega.
- La búsqueda limita el texto a 100 caracteres y arma el `$search` como documento, sin concatenar texto.
- En producción, OAuth2 Resource Server, y el rate limiting en el API gateway.

### Observabilidad

- Actuator con `health` (grupos liveness y readiness) y `prometheus`.
- El estado de la sincronización (última exitosa, antigüedad y registros omitidos) aparece como detalle de salud, pero no saca a la app de readiness: si el sistema de pedidos cae, la app sigue sirviendo la última copia buena ([ADR-0001](adr/0001-pedidos-desde-copia-local.md)).
- Métricas de Micrometer:
  - duración de cada sincronización;
  - registros insertados, actualizados, eliminados y omitidos, por motivo;
  - latencia por búsqueda;
  - búsquedas sin resultados, la señal más directa de la calidad de la búsqueda.
- Resilience4j publica sus propias métricas de reintentos y circuit breaker.
- Logs JSON con el formato estructurado nativo de Boot (ECS) y `traceId`. Los correos van enmascarados (`j***@example.com`) y nunca se registran cuerpos completos.
- Trazas OTLP opcionales, apagadas por defecto.

## 9. Entorno local y nube

### Entorno de desarrollo en Windows

Hacen falta JDK 21 y Docker; Maven no, porque el repo trae Maven Wrapper. En Windows 10 Home, Docker Desktop queda fuera de soporte oficial: su página de requisitos solo lista Pro, Enterprise y Education 22H2, aunque el build 19045 cumple el mínimo del instalador. También pide la virtualización activada en la BIOS.

En PowerShell como administrador, instala WSL y reinicia:

```powershell
wsl --install
```

Después, el JDK y Docker Desktop:

```powershell
winget install EclipseAdoptium.Temurin.21.JDK
```

```powershell
winget install Docker.DockerDesktop
```

Para verificar:

```powershell
java -version
```

```powershell
docker run --rm hello-world
```

Si Docker Desktop no instala o falla, el plan B es Docker Engine dentro de Ubuntu en WSL2, que Docker sí soporta, aunque obliga a trabajar el repo desde WSL.

### Arranque local para quien evalúa

- `docker compose up` levanta la app y `mongodb-atlas-local`, fijada a una versión 8.0 como la de Atlas Free. Quien evalúa solo necesita Docker; Swagger UI queda en `http://localhost:8080/swagger-ui.html`.
- Dockerfile multi-stage: compila con JDK 21 y corre en JRE 21 con capas extraídas, usuario no root y `-XX:MaxRAMPercentage=75`.
- El perfil `demo` siembra 7 clientes ficticios con correos `@example.com`, sin duplicarlos si se vuelve a correr: uno por cada `userId` real del sistema de pedidos (incluido `12665a1b2c3d4e5f6a7b8c9d0e`, que no es UUID) y uno sin pedidos.
- El puerto `OrderSystem` tiene un segundo adaptador que lee una copia de los JSON guardada en el repo. Se elige por configuración y mantiene viva la demo aunque mockapi.io desaparezca.

### Nube

Según [ADR-0015](adr/0015-ec2-con-docker-y-atlas-free.md):

- **Atlas Free:**
  - un cluster en us-east-1, la misma región que la instancia;
  - un usuario para la app, con lectura y escritura solo en su base;
  - otro de solo lectura para quien evalúa, que se borra al terminar la evaluación;
  - lista de acceso 0.0.0.0/0, como deuda aceptada, para que quien evalúa se conecte desde cualquier IP.
- **Lo primero que se prueba:** que el autocompletado responda en Atlas Free. Si no, el respaldo es Atlas Flex, de 8 a 30 USD al mes.
- **AWS**, en us-east-1 y dentro de la capa gratuita. Antes que nada, quien administra la cuenta hace tres pasos a mano:
  - las dos alertas de AWS Budgets: una de gasto cero, que cuenta los créditos, y otra de 20 USD al mes sin contarlos;
  - `MONGODB_URI` y la API key en Parameter Store como SecureString, con la CLI, porque CloudFormation no los crea;
  - `cdk bootstrap` en us-east-1, una sola vez.
- **El stack de CDK en Java**, en `infra/`, crea lo demás ([ADR-0016](adr/0016-infraestructura-con-cdk-en-java.md)):
  - ECR Public para la imagen, que guarda hasta 50 GB sin costo;
  - una EC2 t4g.small en la VPC por omisión y en el modo estándar de CPU, con Amazon Linux 2023, Docker Compose, un disco gp3 de 8 GB, una Elastic IP y un grupo de seguridad que solo abre los puertos 80 y 443;
  - un rol para la instancia que solo lee esos parámetros y permite entrar con Session Manager, sin SSH; la imagen pública se descarga sin credenciales;
  - el proveedor OIDC de GitHub, si la cuenta no lo tiene, y un rol de IAM para que GitHub Actions publique la imagen para ARM en ECR Public y despliegue con Run Command, sin llaves guardadas ni permisos sobre la infraestructura;
  - el documento de Run Command con que se despliega: escribe Compose, Caddy y el script de despliegue en la instancia, y solo acepta imágenes de ECR Public.
- **En la instancia:**
  - la app con el perfil `cloud` y un límite de memoria, para que la JVM deje espacio a Caddy y al sistema en los 2 GB;
  - Caddy, con un certificado de Let's Encrypt para un nombre que apunte a la Elastic IP: un dominio propio o uno de sslip.io;
  - los logs, con la rotación de Docker.
- **Al terminar la evaluación:** se borra el repositorio de ECR Public con sus imágenes, se corre `cdk destroy` y después se borran el stack `CDKToolkit`, su bucket y los dos parámetros ([guía de despliegue](despliegue.md#al-terminar-la-evaluación)).

## 10. Entregables

- **README** en español: qué resuelve, arranque en tres comandos, arquitectura, enlaces a ADRs y glosario, cómo probar, cómo desplegar y la URL en la nube.
- **Diagramas** en Mermaid, que GitHub muestra ya dibujados: C4 de contexto, contenedores y componentes, más las secuencias de sincronización y de búsqueda.
- **Colección `.http`** para la demo, además de Swagger UI.
- **Capturas** en `docs/capturas/`, tomadas al cerrar cada fase para no rehacerlas al final.
- **Video** de 10 a 12 minutos:

| Minutos | Bloque |
|---|---|
| 1 | El problema y lo que pide el examen |
| 3 | Diseño de alto nivel: contexto, módulos, ADRs clave y por qué no hay MVC |
| 2 | Recorrido del código: dominio, puertos, adaptadores y ArchUnit |
| 3 | Demo: alta de cliente, sincronización, `orders` y búsquedas con errores reales (§6) |
| 1 | Calidad: pruebas, cobertura, Checkstyle y CI |
| 1 | Nube y camino a producción (§1) |

- **Mensaje de entrega:** URL del repo, URL en la nube, API key, cadena de conexión de solo lectura e instrucciones para correrlo en local.

## 11. Fases de implementación

Las estimaciones son orientativas, en días de trabajo enfocado: unos 10 en total. Cada fase cierra con CI en verde y con sus capturas.

### Fase 0. Entorno y repositorio (medio día)

- Instalar WSL2, JDK 21 y Docker (§9).
- `git init`, repo público en GitHub y primer commit con el glosario, los ADRs y este plan.
- Abrir desde ya la cuenta de Atlas. En la de AWS, revisar el saldo de créditos, su vencimiento y el plan de la cuenta (§12), y crear las dos alertas de AWS Budgets (§9).
- **Listo cuando** `docker run --rm hello-world` funciona y el repo existe en GitHub.

### Fase 1. Esqueleto con calidad desde el inicio (1 día)

- Proyecto Spring Boot 3.5.16 con Maven Wrapper, paquetes por módulo y hilos virtuales.
- Checkstyle, JaCoCo, ArchUnit, Surefire y Failsafe.
- Problem Details, logs ECS, Actuator y API key.
- Dockerfile y `compose.yaml` con atlas-local.
- GitHub Actions, Dependabot, CodeQL y protección de `main`.
- **Listo cuando** CI está en verde y `docker compose up` responde `UP` en `/actuator/health`.

### Fase 2. Contrato (medio día)

- `openapi.yaml` completo, con ejemplos de los datos reales y el esquema de la API key.
- Interfaces generadas con openapi-generator y Swagger UI publicando el mismo archivo.
- **Listo cuando** Swagger UI muestra el contrato completo y las interfaces generadas compilan.

### Fase 3. Clientes y direcciones (1.5 días)

- Dominio con sus reglas: hasta 10 direcciones y exactamente una predeterminada.
- Casos de uso y adaptadores de Mongo y web: ETag e `If-Match`, 409 por duplicados y borrado definitivo.
- **Listo cuando** el CRUD funciona desde Swagger UI con la API key y el módulo pasa el 80%.

### Fase 4. Sincronización y pedidos (2 días)

- Puerto `OrderSystem` con sus dos adaptadores: mockapi y la copia JSON.
- Capa anticorrupción con las reglas de datos sucios, Resilience4j, ShedLock y disparadores.
- Evento `OrdersSynchronized`, recálculo de `orders` (también al crear un cliente, que hasta esta fase nace sin pedidos) y endpoints de pedidos.
- **Listo cuando**, tras sincronizar, el cliente `75c97531-abf5-4524-8107-90aa48d08efc` muestra sus 3 pedidos, y los pedidos 30100916760987 y 632005897 muestran sus artículos sin detalle.

### Fase 5. Búsqueda flexible (2 días)

- Normalización, proyección de Búsqueda, índices y consultas por campo.
- Endpoints de búsqueda y sus métricas.
- **Listo cuando** todos los casos de §6 pasan contra atlas-local.

### Fase 6. Nube (1.5 días)

- Atlas Free y prueba de autocompletado.
- En la máquina de quien despliega: la CLI de AWS, Node.js 22 o posterior y la CLI de CDK.
- Los dos parámetros en Parameter Store, `cdk bootstrap` y el stack de CDK en `infra/`, con sus pruebas en un job aparte de CI (§9, [ADR-0016](adr/0016-infraestructura-con-cdk-en-java.md)).
- Despliegue desde GitHub Actions, con la [guía de despliegue](despliegue.md) para quien administra la cuenta.
- **Listo cuando** `cdk deploy` crea el stack desde cero, un merge a `main` despliega solo, la instancia sincroniza cada 5 minutos y la URL pública responde por HTTPS con la API key.

### Fase 7. Entregables (1 día)

- README, diagramas, colección `.http`, video y mensaje de entrega.
- **Listo cuando** alguien sin contexto levanta el proyecto solo con el README.

### Si el tiempo aprieta

Lo que el examen exige no se recorta: las actividades 1 a 4, Checkstyle, Javadoc, pruebas unitarias, el arranque local con datos, el video y la arquitectura hexagonal. Esto sí se puede recortar, en este orden:

1. CodeQL, Dependabot y la protección de `main`.
2. Prometheus y las trazas OTLP; `health` se queda.
3. El despliegue desde GitHub Actions con OIDC: la imagen se construye y se levanta a mano en la instancia, entrando con Session Manager.
4. ETag e `If-Match`, y ShedLock, que con una sola instancia no hace falta.
5. El circuit breaker; los timeouts y los reintentos se quedan.

## 12. Riesgos

| Riesgo | Mitigación |
|---|---|
| Quien evalúa esperaba un CRUD completo de pedidos | ADR-0001 lo explica y el video lo cuenta: los pedidos pertenecen al sistema de pedidos y el examen pide consultarlos de ahí |
| Quien evalúa teclea mal un número de pedido y no encuentra nada | Es deliberado (ADR-0011), y el video lo muestra: `20251208711700070401` y `20251208711600070401` difieren en un dígito y son de clientes distintos |
| mockapi.io limita o borra el proyecto | Adaptador con la copia JSON del repo, y la última copia buena en la base |
| Docker Desktop falla en Windows 10 Home | Plan B: Docker Engine en WSL2 |
| El autocompletado no responde en Atlas Free | Se probó primero en la fase 6 y responde: los 15 casos de §6 dan lo mismo que en atlas-local. El respaldo era Atlas Flex |
| Boot 3.5 ya no recibe parches gratuitos | Dependabot, y la migración a Boot 4 encabeza el camino a producción (§13) |
| El índice de búsqueda tarda segundos en ponerse al día | Las pruebas esperan a que esté consultable; está documentado en ADR-0007 y ADR-0014 |
| Los créditos de AWS se acaban o caducan, o el plan gratuito suspende la cuenta durante la evaluación | La cuenta ya está en el plan de pago, que sigue usando los créditos, y la alerta de gasto cero de AWS Budgets avisa en cuanto algo se vaya a cobrar a la tarjeta |
| Algo fuera de la capa gratuita gasta los créditos, como un balanceador o un NAT Gateway olvidados | Las pruebas del stack de CDK fallan si aparece alguno. Además, la alerta de 20 USD al mes y `cdk destroy` al terminar la evaluación, que también libera la Elastic IP |
| Let's Encrypt no emite el certificado para el nombre de sslip.io | Un dominio propio que apunte a la Elastic IP |
| La instancia se queda sin memoria: la JVM, Caddy y el sistema comparten 2 GB | Límite de memoria al contenedor de la app y reinicio automático de Docker |
| Quien evalúa no encuentra la API key | README, mensaje de entrega y el botón *Authorize* de Swagger UI |

## 13. Después del examen: camino a producción

1. Migrar a Java 25 y Spring Boot 4 ([ADR-0006](adr/0006-java-21-y-spring-boot-3-5.md)), junto con Testcontainers 2.x.
2. Alimentar la copia con eventos del sistema de pedidos en lugar de la sincronización programada ([ADR-0001](adr/0001-pedidos-desde-copia-local.md)).
3. OAuth2 Resource Server y API gateway ([ADR-0012](adr/0012-api-key-en-todo-el-api.md)).
4. Cluster de Atlas dedicado con red privada (PrivateLink), para cerrar la lista de acceso abierta ([ADR-0015](adr/0015-ec2-con-docker-y-atlas-free.md)).
5. Sinónimos y ajuste de relevancia guiados por las búsquedas sin resultados.
6. PIT, pruebas de carga con objetivos de latencia para el type ahead, y SLOs con alertas.
7. Bitácora de cambios a datos personales y políticas de retención (LFPDPPP).

## 14. Versiones verificadas y contexto

Versiones confirmadas el 4 de diciembre de 2026:

| Pieza | Versión |
|---|---|
| Java | 21 (LTS) |
| Spring Boot | 3.5.16, último parche de la línea 3.5 (25 de junio de 2026); sin parches gratuitos desde el 30 de junio de 2026 |
| springdoc-openapi-starter-webmvc-ui | 2.10.1 |
| openapi-generator-maven-plugin | 7.28.0, con `interfaceOnly` y `useSpringBoot3` |
| Checkstyle | 14.5.0, dentro de maven-checkstyle-plugin 3.6.0 |
| ArchUnit | 1.5.1 |
| resilience4j-spring-boot3 | 2.4.0 |
| ShedLock (`shedlock-core` y `shedlock-provider-mongo`) | 7.12.0 |
| WireMock (`wiremock-standalone`, solo en pruebas) | 3.13.2 |
| Testcontainers | 1.21.x, la que administra Boot 3.5 |
| Docker Desktop | 4.31 o posterior, que pide `mongodb-atlas-local` |
| aws-cdk-lib | 2.278.0, con las banderas recomendadas de esa versión en `infra/cdk.json` |
| Docker Compose en la instancia | 5.8.1, verificado con su SHA-256 |
| Caddy | 2.11.9 |

Las demás dependencias van en la versión que administra Boot o en la última estable al crear el proyecto.

Lo que la investigación de los últimos 30 días y la verificación aportaron al plan:

- Spring Boot 4.2 y Java 25 ya están disponibles; aun así se eligió Java 21 con Boot 3.5 por la madurez de su ecosistema ([ADR-0006](adr/0006-java-21-y-spring-boot-3-5.md)).
- MongoDB Search es GA en MongoDB Community desde junio de 2026, así que la búsqueda no amarra a Atlas.
- Spring Data MongoDB no tiene un builder tipado para `$search`; el adaptador arma el stage.
- Atlas Free admite MongoDB Search con hasta 3 índices y definiciones de hasta 3 KB.
- AWS App Runner dejó de aceptar clientes nuevos el 30 de abril de 2026. Su reemplazo, ECS Express Mode, no escala a cero, así que para la demo sale más barata una EC2 ([ADR-0015](adr/0015-ec2-con-docker-y-atlas-free.md)).
- Hasta el 31 de diciembre de 2026, AWS regala a todas las cuentas 750 horas al mes de t4g.small; desde el 1 de enero de 2027 se cobra a precio normal. Las cuentas abiertas desde el 15 de julio de 2025 reciben créditos que, según los términos del programa, caducan a los 12 meses, y su plan gratuito termina a los 6 meses o al agotarlos.
- Casi toda la demo usa servicios que AWS no cobra nunca: IAM, CloudFormation, Run Command, Session Manager, Parameter Store, ECR Public y Budgets. Solo la IPv4 pública, el disco y el bucket del bootstrap de CDK gastan créditos desde el primer día ([ADR-0015](adr/0015-ec2-con-docker-y-atlas-free.md), [ADR-0016](adr/0016-infraestructura-con-cdk-en-java.md)).
- Docker Desktop solo soporta versiones de Windows dentro del ciclo de servicio de Microsoft.
