package mx.com.liverpool.customerorders.search.domain;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Normaliza el texto buscable (ADR-0010). Se aplica igual a los datos de la proyección y a la
 * consulta, así que los dos se comparan en la misma forma.
 *
 * <ol>
 *   <li>Pasa a minúsculas y quita los acentos: {@code "Angelópolis"} queda {@code "angelopolis"}.
 *   <li>Quita los apóstrofos, como el ´ de {@code "Levi´s"}, para que no partan la palabra.
 *   <li>Convierte en espacio cualquier otro carácter que no sea letra ni número, y deja un solo
 *       espacio entre palabras: {@code "Zelda: Breathe"} queda {@code "zelda breathe"}.
 * </ol>
 *
 * <p>La forma compacta es la normalizada sin espacios: {@code "Play Station 5"} queda
 * {@code "playstation5"}, y así {@code "playstation"} la encuentra.
 */
public final class SearchText {

  private static final Pattern MARKS = Pattern.compile("\\p{M}+");
  private static final Pattern APOSTROPHES = Pattern.compile("['‘’´`ʼ]+");
  private static final Pattern SEPARATORS = Pattern.compile("[^\\p{L}\\p{N}]+");

  private SearchText() {}

  /**
   * Normaliza un texto.
   *
   * @param text el texto
   * @return el texto normalizado; vacío si no tiene letras ni números
   */
  public static String normalize(String text) {
    String lowerCase = text.toLowerCase(Locale.ROOT);
    String decomposed = Normalizer.normalize(lowerCase, Normalizer.Form.NFD);
    String withoutAccents = MARKS.matcher(decomposed).replaceAll("");
    String withoutApostrophes = APOSTROPHES.matcher(withoutAccents).replaceAll("");
    return SEPARATORS.matcher(withoutApostrophes).replaceAll(" ").strip();
  }

  /**
   * Normaliza un texto y le quita los espacios.
   *
   * @param text el texto
   * @return la forma compacta; vacía si no tiene letras ni números
   */
  public static String compact(String text) {
    return normalize(text).replace(" ", "");
  }
}
