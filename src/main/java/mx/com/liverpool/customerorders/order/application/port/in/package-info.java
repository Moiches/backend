/**
 * Puertos de entrada de Pedidos: los casos de uso que ofrece el módulo, las vistas de solo
 * lectura que devuelven y las excepciones que lanzan.
 *
 * <p>Son la única puerta al módulo, tanto para los adaptadores de entrada como para los demás
 * módulos. Por eso las consultas devuelven vistas con tipos de shared y de Java, y no el dominio
 * de Pedidos, que los demás módulos no pueden ver.
 */
package mx.com.liverpool.customerorders.order.application.port.in;
