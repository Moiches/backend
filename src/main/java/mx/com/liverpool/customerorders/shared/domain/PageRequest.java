package mx.com.liverpool.customerorders.shared.domain;

/**
 * Qué página de una lista se pide: su número, desde 0, y cuántos elementos trae.
 *
 * @param page número de página, desde 0
 * @param size elementos por página, de 1 a {@value #MAX_SIZE}
 */
public record PageRequest(int page, int size) {

  /** Máximo de elementos por página. */
  public static final int MAX_SIZE = 100;

  /**
   * Crea la solicitud de página.
   *
   * @throws InvalidValueException si la página es negativa o el tamaño está fuera de rango
   */
  public PageRequest {
    if (page < 0) {
      throw new InvalidValueException("page", "Debe ser mayor o igual que 0.");
    }
    if (size < 1 || size > MAX_SIZE) {
      throw new InvalidValueException("size", "Debe estar entre 1 y " + MAX_SIZE + ".");
    }
  }

  /**
   * Calcula cuántos elementos hay antes de esta página.
   *
   * @return los elementos que se saltan para llegar a la página
   */
  public long offset() {
    return (long) page * size;
  }
}
