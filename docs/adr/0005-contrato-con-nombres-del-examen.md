# El contrato JSON conserva los nombres del examen aunque no describan bien el dato

El contrato expone los nombres que usan el examen y el sistema de pedidos (`userId`, `orders`, `orderRef`, `orderStatus`, `storeName`, `displayName`, `itemId`) para que cualquiera que conozca esas fuentes los reconozca. Dentro del código, el dominio usa nombres precisos en inglés: `orderStatus` es la fecha estimada de entrega (`EstimatedDeliveryDate`), no un estatus, e `itemId` identifica un artículo dentro de un pedido (número de pedido + SKU), no un producto. La traducción entre ambos vocabularios ocurre solo en los adaptadores.

La traducción de cada término del glosario es fija, para que el código no invente sinónimos:

| Glosario | Código | JSON |
|---|---|---|
| Cliente | `Customer` | |
| Identificador de cliente | `CustomerId` | `userId` |
| Dirección de envío | `ShippingAddress` | |
| Dirección predeterminada | `ShippingAddress.isDefault()` | `isDefault` |
| Sistema de pedidos | `OrderSystem` (puerto de salida) | |
| Pedido | `Order` | |
| Número de pedido | `OrderNumber` | `orderRef` |
| Artículo | `OrderItem` | |
| Código de artículo | `OrderItemId` | `itemId` |
| Detalle del artículo | `ItemDetail` | |
| Artículo sin detalle | `OrderItem` con `detail()` vacío | `detailAvailable: false` |
| Nombre del artículo | `displayName` | `displayName` |
| Estado de entrega del artículo | `DeliveryStatus` | `deliveryStatus` |
| SKU | `Sku` | `skuId` |
| Canal de venta | `SalesChannel` (`ONLINE`, `PHYSICAL_STORE`) | `salesChannel` (`online`, `physical`) |
| Fecha estimada de entrega | `EstimatedDeliveryDate` | `orderStatus` |
| Tienda | `Store` | `storeName` |
| Búsqueda flexible | módulo `search` | |
