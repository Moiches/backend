/**
 * Adaptador web de Pedidos: implementa las interfaces generadas de {@code openapi.yaml} para
 * consultar un pedido y sincronizar a demanda.
 *
 * <p>Traduce las vistas de los puertos de entrada a los DTOs del contrato y las excepciones del
 * módulo a Problem Details. Los pedidos de un cliente los atiende el adaptador web de Clientes,
 * porque es quien sabe si el cliente existe.
 */
package mx.com.liverpool.customerorders.order.adapter.in.web;
