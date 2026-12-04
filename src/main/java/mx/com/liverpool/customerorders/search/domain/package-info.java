/**
 * Dominio de Búsqueda: la normalización del texto y las reglas de cada campo buscable.
 *
 * <p>La normalización vive aquí y no en el índice (ADR-0010), así que cambiar de motor de
 * búsqueda no cambia las reglas. Es Java puro.
 */
package mx.com.liverpool.customerorders.search.domain;
