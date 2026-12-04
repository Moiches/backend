# Los pedidos se leen de una copia local, nunca del sistema de pedidos en vivo

Los pedidos y artículos pertenecen al sistema de pedidos (en el examen, mockapi). Este servicio mantiene una copia de solo lectura en MongoDB, sincronizada a través de una capa anticorrupción, y nunca escribe en el origen. La búsqueda flexible hace una consulta por tecla y el origen no sirve para eso: filtra por subcadena (`orderRef=3010091676` también devuelve `30100916760987`), no tolera acentos ni errores de ortografía, responde 404 cuando un filtro no encuentra nada y trae referencias rotas (pedidos que apuntan a artículos inexistentes).

## Opciones consideradas

- Consultar el origen en cada petición y filtrar en memoria: acopla la latencia y la disponibilidad del servicio a un tercero.
- Escribir también en el origen: mockapi viene en el enunciado del examen y muy probablemente es compartido con el evaluador; modificarlo puede romper sus datos.

## Consecuencias

- La copia es eventualmente consistente con el origen.
- En el examen la sincronización es programada. En producción la alimentarían eventos del sistema de pedidos, con un consumidor idempotente que respete el orden por versión.
- El API de pedidos es de solo lectura.
- Si el sistema de pedidos no responde, la app sigue lista y sirve la última copia buena; la antigüedad de la copia se ve en la salud y en las métricas.
- Un segundo adaptador lee una copia de los JSON del sistema de pedidos guardada en el repo, para que la demo funcione aunque mockapi.io no esté disponible.
