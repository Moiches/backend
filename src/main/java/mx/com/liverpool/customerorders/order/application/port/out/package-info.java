/**
 * Puertos de salida de Pedidos: lo que el módulo necesita del exterior para sincronizar y
 * consultar la copia local.
 *
 * <p>El sistema de pedidos, la copia en MongoDB, el resultado de cada sincronización, el candado
 * que evita corridas encimadas, la publicación de eventos y las métricas. Los implementan los
 * adaptadores de salida.
 */
package mx.com.liverpool.customerorders.order.application.port.out;
