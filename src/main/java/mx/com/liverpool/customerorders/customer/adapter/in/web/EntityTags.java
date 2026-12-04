package mx.com.liverpool.customerorders.customer.adapter.in.web;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import mx.com.liverpool.customerorders.customer.application.port.in.VersionCondition;
import mx.com.liverpool.customerorders.customer.domain.Customer;
import org.springframework.http.ETag;
import org.springframework.lang.Nullable;

/**
 * Traduce la versión de un cliente a los encabezados {@code ETag} e {@code If-Match}.
 *
 * <p>El {@code ETag} es la versión entre comillas, por ejemplo {@code "3"}. {@code If-Match} se
 * compara de forma fuerte, como pide el RFC 9110: un {@code ETag} débil ({@code W/"3"}) o mal
 * formado nunca coincide.
 */
final class EntityTags {

  private static final Pattern VERSION = Pattern.compile("\\d{1,18}");

  private EntityTags() {}

  /**
   * Calcula el {@code ETag} de un cliente.
   *
   * @param customer el cliente
   * @return su versión entre comillas
   */
  static String of(Customer customer) {
    return ETag.quoteETagIfNecessary(Long.toString(customer.version()));
  }

  /**
   * Traduce el encabezado {@code If-Match} a una condición sobre la versión del cliente.
   *
   * @param ifMatch el encabezado, o {@code null} si no llegó
   * @return cualquier versión si no llegó o es {@code *}; si no, las versiones que enumera
   */
  static VersionCondition versionCondition(@Nullable String ifMatch) {
    if (ifMatch == null || ifMatch.isBlank()) {
      return VersionCondition.any();
    }
    Set<Long> versions = new HashSet<>();
    for (ETag tag : ETag.parse(ifMatch)) {
      if (tag.isWildcard()) {
        return VersionCondition.any();
      }
      if (!tag.weak() && VERSION.matcher(tag.tag()).matches()) {
        versions.add(Long.parseLong(tag.tag()));
      }
    }
    return VersionCondition.oneOf(versions);
  }
}
