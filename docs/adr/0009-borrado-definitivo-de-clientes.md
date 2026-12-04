# Borrar un cliente es definitivo

`DELETE /api/v1/customers/{userId}` elimina al cliente y sus direcciones de envío en lugar de marcarlo como borrado, para atender el derecho de cancelación (derechos ARCO) sobre datos personales. Sus pedidos no se tocan: pertenecen al sistema de pedidos y siguen apareciendo en la búsqueda.

## Opciones consideradas

- Borrado lógico (una marca `deleted`): permite recuperar al cliente, pero conserva datos personales que el titular pidió eliminar.
