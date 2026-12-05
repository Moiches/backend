# Gestión de pedidos Liverpool

Solución al examen técnico backend de Liverpool: APIs de clientes, direcciones de envío y pedidos, con búsqueda flexible sobre MongoDB. Usa Java 21, Spring Boot 3.5 y arquitectura hexagonal.

> En construcción. Este README crecerá con la arquitectura, la demo y la URL en la nube.

## Cómo correrlo

Solo necesitas Docker para levantar la app junto con MongoDB Atlas Local:

```powershell
docker compose up --build
```

La app queda en `http://localhost:8080`. `/actuator/health` está abierto; todo `/api/v1/**` exige el encabezado `X-API-Key` con la clave de demo de [.env.example](.env.example).

Swagger UI queda en `http://localhost:8080/swagger-ui.html` y muestra el contrato del API. Para probar un endpoint desde ahí, captura la API key con el botón *Authorize*. Los ejemplos del contrato sirven para recorrer el CRUD de clientes: crea uno, agrégale direcciones y, antes de actualizarlo, consúltalo para mandar su `ETag` en `If-Match`.

Los pedidos son de solo lectura: la app los copia del sistema de pedidos al arrancar y cada 5 minutos, y `POST /api/v1/sync` los copia a demanda. El cliente del ejemplo de `POST /api/v1/customers` ya tiene 3 pedidos: al crearlo, su `orders` los trae, y `GET /api/v1/orders/632005897` muestra un artículo sin detalle. Sin red, o si mockapi no responde, pon `ORDER_SYSTEM_SOURCE=json-copy` en `.env` para usar la copia JSON del repositorio.

La búsqueda flexible tiene dos endpoints: `GET /api/v1/orders/search` busca pedidos por `orderRef`, `orderStatus` (la fecha estimada de entrega) y `storeName`, y `GET /api/v1/items/search` busca artículos por `displayName`. No importan mayúsculas, acentos ni signos, y la tienda y el nombre del artículo toleran un error de ortografía: `storeName=monterey` encuentra «Monterrey Centro» y `displayName=playstation`, «Play Station 5». La búsqueda se pone al día unos segundos después de cada sincronización. Los casos de la [sección 6 del plan](docs/plan.md#6-búsqueda-flexible) sirven de guion para probarla.

Para compilar y probar fuera de Docker hace falta el JDK 21. Maven no, porque el repo trae Maven Wrapper. Las pruebas unitarias, ArchUnit y Checkstyle corren sin Docker:

```powershell
./mvnw test
```

Las pruebas de integración usan Testcontainers y sí necesitan Docker:

```powershell
./mvnw verify
```

## En la nube

La demo corre en AWS, en una EC2 con Docker Compose y Caddy para el HTTPS, con la base en Atlas Free ([ADR-0015](docs/adr/0015-ec2-con-docker-y-atlas-free.md)). El stack de CDK en Java de `infra/` crea la infraestructura ([ADR-0016](docs/adr/0016-infraestructura-con-cdk-en-java.md)). Cada merge a `main` publica la imagen y la despliega desde GitHub Actions. La [guía de despliegue](docs/despliegue.md) explica cómo crear todo, operarlo y borrarlo al terminar.

Las pruebas del stack corren sin credenciales de AWS, pero necesitan Node.js 22 o posterior:

```powershell
./mvnw -f infra/pom.xml verify
```

## Documentación

- [Plan del reto](docs/plan.md): solución propuesta, cobertura del examen, fases y riesgos.
- [Contrato del API](src/main/resources/static/openapi.yaml): OpenAPI 3.0.3, escrito antes que el código, con ejemplos de los datos reales. De él se generan las interfaces del adaptador REST.
- [Glosario](GLOSSARY.md): el lenguaje del dominio.
- [Decisiones de arquitectura](docs/adr/): un ADR por decisión.
- [Despliegue en AWS](docs/despliegue.md): la infraestructura paso a paso, la operación y el borrado.
