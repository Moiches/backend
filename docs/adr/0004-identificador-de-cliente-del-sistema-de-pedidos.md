# El cliente se identifica con el identificador del sistema de pedidos

El identificador de cliente (`userId`) lo envía quien crea el cliente, porque es el mismo que el sistema de pedidos usa en sus pedidos; es la llave única del cliente y nunca cambia. Se valida con un patrón amplio y no como UUID, porque los datos reales incluyen un identificador que no es UUID (`12665a1b2c3d4e5f6a7b8c9d0e`). El correo también es único, sin distinguir mayúsculas, y crear un cliente con un identificador existente responde 409.

## Opciones consideradas

- Identificador generado por el servidor, con el `userId` externo como campo aparte: dos identidades para la misma persona sin ganar nada.
- Validación UUID estricta: rechazaría al dueño de un pedido real.
