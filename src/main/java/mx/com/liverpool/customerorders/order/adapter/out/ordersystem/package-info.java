/**
 * Adaptador de salida de Pedidos para el sistema de pedidos: lo descarga de mockapi o de la copia
 * JSON del repositorio, y lo traduce con una capa anticorrupción.
 *
 * <p>La capa anticorrupción es la única que conoce los nombres y las mañas del sistema de pedidos,
 * como {@code canal} u {@code orderStatus}. Un dato sucio no tumba la descarga: el registro se
 * corrige, se conserva sin el dato o se omite, y cada caso queda en el log y en una métrica.
 */
package mx.com.liverpool.customerorders.order.adapter.out.ordersystem;
