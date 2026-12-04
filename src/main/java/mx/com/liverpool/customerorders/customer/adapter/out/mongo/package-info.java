/**
 * Adaptador de salida de Clientes para MongoDB: implementa el repositorio de clientes sobre la
 * colección {@code customers}.
 *
 * <p>Cada cliente es un documento con sus direcciones de envío embebidas, así que un cambio de
 * dirección se guarda de forma atómica junto con el resto del cliente.
 */
package mx.com.liverpool.customerorders.customer.adapter.out.mongo;
