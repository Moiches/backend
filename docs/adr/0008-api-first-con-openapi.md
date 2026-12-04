# El contrato del API se escribe primero (API-first)

El contrato vive en `openapi.yaml`, escrito a mano y revisado antes que el código. openapi-generator produce las interfaces del adaptador REST (`interfaceOnly`) y Swagger UI publica ese mismo archivo, así que la documentación no puede desviarse de lo implementado. El código generado queda fuera de Checkstyle y de la cobertura.

## Opciones consideradas

- Code-first con springdoc: menos pasos, pero el contrato se vuelve un subproducto de las anotaciones y es fácil romperlo sin notarlo.
