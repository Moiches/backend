package mx.com.liverpool.customerorders.search.application.port.in;

/**
 * Deja la proyección de búsqueda igual a la copia local de los pedidos (ADR-0014).
 *
 * <p>Se llama al terminar cada sincronización. Repetirla sin cambios en los pedidos no escribe
 * nada.
 */
public interface RebuildSearchProjection {

  /**
   * Reconstruye la proyección con todos los pedidos y sus artículos con detalle.
   *
   * @return cuántos pedidos y artículos quedaron, y qué se escribió y borró
   */
  RebuiltProjection rebuild();
}
