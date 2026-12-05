# Gestión de pedidos Liverpool

Solución al examen técnico backend de Liverpool: APIs de clientes, direcciones de envío y pedidos, con búsqueda flexible sobre MongoDB. Usa Java 21, Spring Boot 3.5 y arquitectura hexagonal.

- **Clientes y direcciones de envío:** CRUD completo, con concurrencia optimista por `ETag`.
- **Pedidos:** de solo lectura. La app los copia del sistema de pedidos al arrancar y cada 5 minutos, y cada cliente trae los suyos en `orders`.
- **Búsqueda flexible:** pedidos por número, fecha estimada de entrega y tienda, y artículos por nombre. No importan mayúsculas, acentos ni signos, y la tienda y el nombre del artículo toleran un error de ortografía.

## Pruébalo en la nube

La demo corre en AWS, con su contrato en [Swagger UI](https://32-198-220-99.sslip.io/swagger-ui.html). [`/actuator/health`](https://32-198-220-99.sslip.io/actuator/health) está abierto; todo `/api/v1/**` exige el encabezado `X-API-Key`, cuya clave va en el mensaje de entrega y no en el repo. En Swagger UI se captura con el botón *Authorize*. Trae los mismos 6 clientes de prueba que el arranque local.

## Cómo correrlo en local

Solo necesitas Git y Docker:

```shell
git clone https://github.com/Moiches/backend.git
cd backend
docker compose up --build
```

La app queda en `http://localhost:8080` junto con MongoDB Atlas Local. `/actuator/health` está abierto; todo `/api/v1/**` exige el encabezado `X-API-Key` con la clave de demo de [.env.example](.env.example).

Arranca con 6 clientes de prueba del perfil `demo`, todos con correos `@example.com`: uno por cada `userId` del sistema de pedidos salvo el de María, y uno sin pedidos. `GET /api/v1/customers` los lista, cada uno con sus pedidos en `orders`. Reiniciar no los duplica, y con `SPRING_PROFILES_ACTIVE=default` en `.env` no se siembran.

Swagger UI queda en `http://localhost:8080/swagger-ui.html` y muestra el contrato del API. Para probar un endpoint desde ahí, captura la API key con el botón *Authorize*. Los ejemplos del contrato sirven para recorrer el CRUD de clientes: crea uno, agrégale direcciones y, antes de actualizarlo, consúltalo para mandar su `ETag` en `If-Match`.

Los pedidos son de solo lectura: la app los copia del sistema de pedidos al arrancar y cada 5 minutos, y `POST /api/v1/sync` los copia a demanda. María, el cliente del ejemplo de `POST /api/v1/customers`, no está entre los de prueba: al crearlo, su `orders` ya trae sus 3 pedidos, y `GET /api/v1/orders/632005897` muestra un artículo sin detalle. Sin red, o si mockapi no responde, pon `ORDER_SYSTEM_SOURCE=json-copy` en `.env` para usar la copia JSON del repositorio.

La búsqueda flexible tiene dos endpoints: `GET /api/v1/orders/search` busca pedidos por `orderRef`, `orderStatus` (la fecha estimada de entrega) y `storeName`, y `GET /api/v1/items/search` busca artículos por `displayName`. `storeName=monterey` encuentra «Monterrey Centro», y `displayName=playstation`, «Play Station 5». La búsqueda se pone al día unos segundos después de cada sincronización.

## Recorrido de la demo

[demo.http](demo.http) recorre el API en orden: el alta de un cliente que nace con sus pedidos, la concurrencia con `ETag` e `If-Match`, sus direcciones y pedidos, la sincronización a demanda y los casos de búsqueda de la [sección 6 del plan](docs/plan.md#6-búsqueda-flexible), cada uno con el resultado que debe dar. Se abre con el cliente HTTP de IntelliJ IDEA o con la extensión REST Client de VS Code.

Apunta a la app local con la clave de demo. Para la nube, cambia `@baseUrl` y `@apiKey` al inicio del archivo, sin guardar la clave en el repo.

## Arquitectura

Es un monolito modular hexagonal: un solo despliegue con tres módulos, Clientes, Pedidos y Búsqueda, cuyos límites verifica ArchUnit en cada build ([ADR-0002](docs/adr/0002-monolito-modular-hexagonal.md)). Los pedidos se consultan de una copia local y no del sistema de pedidos en vivo ([ADR-0001](docs/adr/0001-pedidos-desde-copia-local.md)), y la búsqueda corre sobre MongoDB Search en la misma base ([ADR-0007](docs/adr/0007-mongodb-search-para-busqueda-flexible.md)).

```mermaid
flowchart LR
    usuarios(["Equipo de ventas y sistemas internos"])
    sistema["Sistema de pedidos<br/>mockapi"]
    subgraph servicio ["Servicio de gestión de pedidos"]
        api["API<br/>Java 21 y Spring Boot 3.5<br/>Clientes, Pedidos y Búsqueda"]
        base[("MongoDB con MongoDB Search")]
    end
    usuarios -->|"HTTPS con X-API-Key"| api
    api -->|"Copia los pedidos al arrancar y cada 5 minutos"| sistema
    api -->|"Lee, escribe y busca con $search"| base
```

[docs/arquitectura.md](docs/arquitectura.md) tiene los diagramas C4 de contexto, contenedores y componentes, el despliegue en AWS y las secuencias de sincronización y de búsqueda.

## Pruebas

Para compilar y probar fuera de Docker hace falta el JDK 21. Maven no, porque el repo trae Maven Wrapper. Las pruebas unitarias, ArchUnit y Checkstyle corren sin Docker:

```powershell
./mvnw test
```

Las pruebas de integración usan Testcontainers y sí necesitan Docker:

```powershell
./mvnw verify
```

GitHub Actions corre `./mvnw verify` y genera el Javadoc en cada PR.

## En la nube

La demo corre en AWS, en una EC2 con Docker Compose y Caddy para el HTTPS, con la base en Atlas Free ([ADR-0015](docs/adr/0015-ec2-con-docker-y-atlas-free.md)). El stack de CDK en Java de `infra/` crea la infraestructura ([ADR-0016](docs/adr/0016-infraestructura-con-cdk-en-java.md)). Cada merge a `main` publica la imagen y la despliega desde GitHub Actions. La [guía de despliegue](docs/despliegue.md) explica cómo crear todo, operarlo y borrarlo al terminar.

Las pruebas del stack corren sin credenciales de AWS, pero necesitan Node.js 22 o posterior:

```powershell
./mvnw -f infra/pom.xml verify
```

## Documentación

- [Plan del reto](docs/plan.md): solución propuesta, cobertura del examen, fases y riesgos.
- [Arquitectura](docs/arquitectura.md): diagramas C4, despliegue en AWS y secuencias.
- [Contrato del API](src/main/resources/static/openapi.yaml): OpenAPI 3.0.3, escrito antes que el código, con ejemplos de los datos reales. De él se generan las interfaces del adaptador REST.
- [Glosario](GLOSSARY.md): el lenguaje del dominio.
- [Decisiones de arquitectura](docs/adr/): un ADR por decisión.
- [Despliegue en AWS](docs/despliegue.md): la infraestructura paso a paso, la operación y el borrado.
