# Java 21 y Spring Boot 3.5 en lugar de Java 25 y Spring Boot 4

Usamos Java 21 (LTS) y Spring Boot 3.5 por la madurez y compatibilidad de su ecosistema, aunque la línea 3.x dejó de recibir soporte gratuito en junio de 2026 (el soporte comercial llega a 2032) y Spring Boot 4.2 ya está disponible. Para que la migración a Spring Boot 4 sea barata, desde ahora evitamos lo que esa versión depreca: por ejemplo, usamos `RestClient` y no `RestTemplate`.

## Consecuencias

- Spring Boot 3.5 ya no recibe parches de seguridad gratuitos; la migración a Spring Boot 4 queda en el roadmap.
- Spring Framework 6.2 no trae reintentos integrados; la resiliencia la da Resilience4j.
- Las dependencias se quedan en las versiones que administra Boot 3.5. Testcontainers, por ejemplo, sigue en 1.21.x: la 2.x renombró sus artefactos y se adopta junto con la migración a Boot 4.
