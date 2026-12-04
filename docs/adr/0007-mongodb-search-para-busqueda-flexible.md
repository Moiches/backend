# MongoDB Search para la búsqueda flexible

La búsqueda flexible usa MongoDB Search (`$search`) sobre la copia local de pedidos: `autocomplete` para buscar mientras se escribe y `text` con fuzzy para errores de ortografía, combinados en un `compound`. Queda en la misma base de datos que ya exige el examen, sin una segunda tecnología que sincronizar, y desde junio de 2026 corre también en MongoDB Community, así que no amarra a Atlas.

## Opciones consideradas

- Búsqueda dentro de la aplicación (normalizar y medir distancia en memoria): sencilla con pocos pedidos, pero no escala ni ordena por relevancia.
- Elasticsearch u OpenSearch: más capacidades, a cambio de operar otro clúster y una sincronización de MongoDB hacia él.

## Consecuencias

- El índice es eventualmente consistente: un pedido recién sincronizado tarda unos segundos en aparecer en la búsqueda.
- Spring Data MongoDB no tiene builder tipado para `$search`; el stage se arma en el adaptador.
- En local y en pruebas se usa la imagen `mongodb-atlas-local`, porque MongoDB Search corre en un proceso aparte (`mongot`) que solo existe para Linux.
- Los artículos se indexan en su propia colección, un documento por artículo, porque la búsqueda por nombre devuelve artículos y no pedidos. Son 2 índices de búsqueda, dentro del límite de 3 de Atlas Free.
