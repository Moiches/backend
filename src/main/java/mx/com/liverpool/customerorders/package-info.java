/**
 * Servicio de gestión de pedidos: clientes, direcciones de envío, pedidos y búsqueda flexible.
 *
 * <p>Es un monolito modular hexagonal (ADR-0002). Cada módulo vive en su subpaquete
 * ({@code customer}, {@code order} y {@code search}) y es dueño de sus datos; {@code shared} reúne
 * lo que todos usan. Dentro de cada módulo, {@code domain} y {@code application} forman el núcleo,
 * escrito en Java puro; {@code adapter} traduce entre el núcleo y el exterior, y {@code config} lo
 * conecta con Spring. Las pruebas de ArchUnit hacen cumplir estas reglas en cada build.
 */
package mx.com.liverpool.customerorders;
