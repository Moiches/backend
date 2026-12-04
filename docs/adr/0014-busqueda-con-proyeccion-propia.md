# Búsqueda guarda su propia copia de pedidos y artículos

Cada módulo es dueño de sus colecciones y ninguno lee las de otro. Búsqueda necesita los pedidos con campos que solo a ella le sirven (ADR-0010), así que mantiene su propia proyección (`search_orders` y `search_items`) y la reconstruye cuando el módulo de Pedidos avisa, dentro del proceso, que terminó una sincronización. Los datos los pide por el puerto de entrada de Pedidos, nunca por la base. Clientes escucha el mismo aviso para recalcular `orders`. Duplicar unos cuantos documentos cuesta poco, y Búsqueda podría separarse en su propio servicio alimentado por el mismo evento.

## Opciones consideradas

- Que Búsqueda consulte directo las colecciones de Pedidos: menos código, pero acopla los módulos por la base de datos, donde ArchUnit no lo ve.

## Consecuencias

- La búsqueda se pone al día unos segundos después de cada sincronización.
