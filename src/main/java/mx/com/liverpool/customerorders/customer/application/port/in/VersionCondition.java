package mx.com.liverpool.customerorders.customer.application.port.in;

import java.util.Set;

/**
 * Condición sobre la versión de un cliente para aplicar un cambio, como la que expresa el
 * encabezado {@code If-Match}.
 *
 * <p>{@link #any()} acepta cualquier versión; {@link #oneOf(Set)}, solo las indicadas. Una
 * condición con un conjunto vacío nunca se cumple.
 */
public sealed interface VersionCondition {

  /**
   * Condición que acepta cualquier versión.
   *
   * @return la condición
   */
  static VersionCondition any() {
    return AnyVersion.INSTANCE;
  }

  /**
   * Condición que acepta solo las versiones indicadas.
   *
   * @param versions las versiones aceptadas
   * @return la condición
   */
  static VersionCondition oneOf(Set<Long> versions) {
    return new OneOfVersions(Set.copyOf(versions));
  }

  /**
   * Indica si una versión cumple la condición.
   *
   * @param version la versión guardada del cliente
   * @return {@code true} si el cambio se puede aplicar sobre esa versión
   */
  boolean isMetBy(long version);

  /** Acepta cualquier versión. */
  enum AnyVersion implements VersionCondition {
    /** La única instancia. */
    INSTANCE;

    @Override
    public boolean isMetBy(long version) {
      return true;
    }
  }

  /**
   * Acepta solo las versiones indicadas.
   *
   * @param versions las versiones aceptadas
   */
  record OneOfVersions(Set<Long> versions) implements VersionCondition {

    @Override
    public boolean isMetBy(long version) {
      return versions.contains(version);
    }
  }
}
