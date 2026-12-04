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

Para compilar y probar fuera de Docker hace falta el JDK 21. Maven no, porque el repo trae Maven Wrapper. Las pruebas unitarias, ArchUnit y Checkstyle corren sin Docker:

```powershell
./mvnw test
```

Las pruebas de integración usan Testcontainers y sí necesitan Docker:

```powershell
./mvnw verify
```

## Documentación

- [Plan del reto](docs/plan.md): solución propuesta, cobertura del examen, fases y riesgos.
- [Contrato del API](src/main/resources/static/openapi.yaml): OpenAPI 3.0.3, escrito antes que el código, con ejemplos de los datos reales. De él se generan las interfaces del adaptador REST.
- [Glosario](GLOSSARY.md): el lenguaje del dominio.
- [Decisiones de arquitectura](docs/adr/): un ADR por decisión.
