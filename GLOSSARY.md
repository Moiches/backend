# Gestión de pedidos Liverpool

Servicio que administra los datos de los clientes de Liverpool y permite consultar y buscar sus pedidos. Los pedidos pertenecen al sistema de pedidos; este servicio solo los lee.

## Lenguaje

### Clientes

**Cliente**:
Persona que hace pedidos en Liverpool.
_Evitar_: usuario, comprador

**Identificador de cliente**:
Código opaco con el que el sistema de pedidos reconoce a un cliente y que lo vincula con sus pedidos; nunca cambia.
_Evitar_: id de usuario

**Dirección de envío**:
Lugar al que se entregan los pedidos de un cliente.
_Evitar_: domicilio, dirección de entrega, datos de entrega

**Dirección predeterminada**:
La dirección de envío que se usa cuando el cliente no elige otra; un cliente con direcciones tiene exactamente una.
_Evitar_: dirección principal

### Pedidos

**Sistema de pedidos**:
Sistema externo dueño de los pedidos y sus artículos; este servicio solo lee de él.
_Evitar_: OMS, mockapi

**Copia local**:
Los pedidos y artículos del sistema de pedidos que este servicio guarda para consultarlos y buscarlos; si el sistema de pedidos falla, conserva la última versión buena.
_Evitar_: caché, réplica

**Sincronización**:
Proceso que actualiza la copia local con el sistema de pedidos: agrega lo nuevo, cambia lo que cambió y borra lo que ya no existe.
_Evitar_: importación, carga

**Dato sucio**:
Valor del sistema de pedidos que no cumple lo esperado, como espacios repetidos, una fecha inválida o un artículo sin detalle; la sincronización lo corrige u omite y lo cuenta por motivo.
_Evitar_: dato corrupto, basura

**Pedido**:
Compra que un cliente hace por un canal de venta; contiene uno o más artículos.
_Evitar_: orden, compra

**Número de pedido**:
Identificador de negocio de un pedido.
_Evitar_: id del pedido, folio

**Artículo**:
Un producto dentro de un pedido, con la cantidad comprada.
_Evitar_: item, producto, línea de pedido

**Código de artículo**:
Identificador de un artículo; se forma con el número de pedido y el SKU.
_Evitar_: código del producto

**Nombre del artículo**:
Texto con el que se muestra un artículo al cliente.
_Evitar_: descripción, título

**Detalle del artículo**:
Lo que el sistema de pedidos informa de un artículo: su SKU, la cantidad, el nombre y el estado de entrega.
_Evitar_: información del artículo, datos del item

**Artículo sin detalle**:
Artículo que un pedido menciona pero cuyo detalle no existe en el sistema de pedidos.
_Evitar_: artículo huérfano, artículo faltante

**Estado de entrega del artículo**:
Texto del sistema de pedidos que describe la situación de un artículo, como «Compra en línea» o «Pedido entregado».
_Evitar_: estatus del artículo

**SKU**:
Código de un producto en el catálogo; el mismo SKU aparece en muchos pedidos.
_Evitar_: código del producto, id del producto

**Canal de venta**:
Medio por el que se hizo un pedido: en línea (app o sitio web) o en tienda física.
_Evitar_: canal, origen

**Fecha estimada de entrega**:
Día en que se espera entregar un pedido.
_Evitar_: estatus del pedido, estado del pedido

**Tienda**:
Tienda Liverpool asociada a un pedido.
_Evitar_: sucursal

### Búsqueda

**Búsqueda flexible**:
Consulta por texto que muestra coincidencias mientras se escribe, sin importar mayúsculas, acentos, signos de puntuación ni errores menores de ortografía.
_Evitar_: búsqueda exacta, filtro

**Texto normalizado**:
Texto en minúsculas, sin acentos ni apóstrofos, con los demás signos como espacio y un solo espacio entre palabras; la búsqueda compara así los datos y lo buscado.
_Evitar_: texto limpio

**Proyección de búsqueda**:
Los pedidos de la copia local y sus artículos con detalle, guardados con sus textos normalizados para buscarlos; se reconstruye después de cada sincronización.
_Evitar_: índice, réplica

**Coincidencia exacta**:
Resultado cuyo texto normalizado es igual a lo buscado; sale antes que los demás.
_Evitar_: coincidencia total

**Coincidencia de prefijo**:
Resultado en el que lo buscado es el inicio de una palabra, del texto escrito sin espacios, del número de pedido o de la fecha estimada de entrega.
_Evitar_: coincidencia parcial

**Coincidencia aproximada**:
Resultado que difiere de lo buscado en un error de ortografía, con la primera letra igual; solo aplica a la tienda y al nombre del artículo, y sale al final.
_Evitar_: coincidencia difusa
