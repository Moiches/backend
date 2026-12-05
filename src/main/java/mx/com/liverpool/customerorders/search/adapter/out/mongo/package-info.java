/**
 * Adaptador de salida de Búsqueda sobre MongoDB: la proyección en {@code search_orders} y
 * {@code search_items}, sus índices de MongoDB Search y las consultas {@code $search}.
 *
 * <p>Las consultas se arman como documentos BSON, nunca concatenando texto, así que lo que se
 * escribe en la búsqueda no puede cambiar su estructura.
 */
package mx.com.liverpool.customerorders.search.adapter.out.mongo;
