/**
 * Adaptador web de Clientes: implementa las interfaces generadas de {@code openapi.yaml} para
 * clientes, sus direcciones de envío y la lista de sus pedidos.
 *
 * <p>Traduce los DTOs del contrato a llamadas a los puertos de entrada, la versión del cliente
 * a {@code ETag} e {@code If-Match}, y las excepciones del módulo a Problem Details.
 */
package mx.com.liverpool.customerorders.customer.adapter.in.web;
