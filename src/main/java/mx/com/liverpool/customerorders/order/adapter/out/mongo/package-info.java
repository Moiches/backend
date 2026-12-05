/**
 * Adaptador de salida de Pedidos para MongoDB: la copia local de los pedidos en {@code orders} y
 * el resultado de cada sincronización en {@code sync_runs}.
 *
 * <p>Cada pedido es un documento con sus artículos embebidos, y su {@code _id} es el número de
 * pedido. Los resultados de las sincronizaciones se borran solos a los 30 días.
 */
package mx.com.liverpool.customerorders.order.adapter.out.mongo;
