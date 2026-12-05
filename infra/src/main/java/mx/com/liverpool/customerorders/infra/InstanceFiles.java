package mx.com.liverpool.customerorders.infra;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** Los archivos de {@code src/main/resources/instance/} que el stack lleva a la instancia. */
final class InstanceFiles {

  private InstanceFiles() {}

  /**
   * Lee un archivo de la instancia con fines de línea de Linux.
   *
   * @param name el nombre del archivo, como {@code deploy.sh}
   * @return el contenido, con {@code \n} como fin de línea
   * @throws IllegalArgumentException si el archivo no existe
   */
  static String read(String name) {
    String path = "/instance/" + name;
    try (InputStream file = InstanceFiles.class.getResourceAsStream(path)) {
      if (file == null) {
        throw new IllegalArgumentException("No existe el archivo de la instancia " + path);
      }
      // Con el autocrlf de Git en Windows, un CRLF rompería los scripts de bash en la instancia.
      return new String(file.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
    } catch (IOException e) {
      throw new UncheckedIOException("No se pudo leer " + path, e);
    }
  }
}
