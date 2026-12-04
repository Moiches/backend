# Gestión de pedidos Liverpool

Solución al examen técnico backend de Liverpool: APIs de clientes, direcciones de envío y pedidos, con búsqueda flexible sobre MongoDB. Usa Java 21, Spring Boot 3.5 y arquitectura hexagonal.

> En construcción. Este README crecerá con la arquitectura, la demo y la URL en la nube.

## Cómo correrlo

Solo necesitas Docker para levantar la app junto con MongoDB Atlas Local:

```powershell
docker compose up --build
```

La app queda en `http://localhost:8080`. `/actuator/health` está abierto; todo `/api/v1/**` exige el encabezado `X-API-Key` con la clave de demo de [.env.example](.env.example).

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
- [Glosario](GLOSSARY.md): el lenguaje del dominio.
- [Decisiones de arquitectura](docs/adr/): un ADR por decisión.
