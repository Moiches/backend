package mx.com.liverpool.customerorders.infra;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * El documento de Run Command que despliega la app: escribe en la instancia los archivos de
 * {@code instance/} (Compose, Caddy y el script de despliegue) y corre el script con la imagen que
 * recibe.
 *
 * <p>GitHub Actions solo puede correr este documento, no comandos cualesquiera, así que a la
 * instancia llega lo que está en el repositorio. Un cambio en esos archivos se aplica con
 * {@code cdk deploy}, porque viven en el stack.
 */
final class DeployDocument {

  /** Nombre fijo del documento, el que corre el job de despliegue. */
  static final String NAME = "customer-orders-deploy";

  /** Directorio de la app en la instancia. */
  static final String APP_DIRECTORY = "/opt/customer-orders";

  /** Los archivos que se escriben en la instancia en cada despliegue. */
  static final List<String> FILES = List.of("compose.yaml", "Caddyfile", "deploy.sh");

  /** Solo imágenes de ECR Public con su tag: el parámetro no puede colar comandos. */
  static final String IMAGE_PATTERN =
      "^public\\.ecr\\.aws/[a-z0-9][a-z0-9._/-]*:[A-Za-z0-9_][A-Za-z0-9._-]{0,127}$";

  /** Cierra cada archivo dentro del script; ninguno de los archivos lo contiene. */
  static final String END_OF_FILE = "__CUSTOMER_ORDERS_EOF__";

  private DeployDocument() {}

  /**
   * Arma el contenido del documento.
   *
   * @param siteAddress el nombre con el que Caddy sirve la app
   * @param mongoDbUriParameter el parámetro SecureString con la cadena de conexión
   * @param apiKeyParameter el parámetro SecureString con la API key
   * @return el contenido, con el esquema 2.2 de los documentos de tipo Command
   */
  static Map<String, Object> content(
      String siteAddress, String mongoDbUriParameter, String apiKeyParameter) {
    List<String> commands = new ArrayList<>();
    commands.add("set -eu");
    commands.add("install -d -m 755 " + APP_DIRECTORY);
    commands.add("cd " + APP_DIRECTORY);
    for (String file : FILES) {
      commands.add("cat > " + file + " <<'" + END_OF_FILE + "'");
      commands.addAll(InstanceFiles.read(file).lines().toList());
      commands.add(END_OF_FILE);
    }
    // Run Command sustituye {{ image }} por el parámetro, ya validado con IMAGE_PATTERN.
    commands.add("export APP_IMAGE='{{ image }}'");
    commands.add("export SITE_ADDRESS='" + siteAddress + "'");
    commands.add("export MONGODB_URI_PARAMETER='" + mongoDbUriParameter + "'");
    commands.add("export API_KEY_PARAMETER='" + apiKeyParameter + "'");
    commands.add("exec bash deploy.sh");

    Map<String, Object> image =
        Map.of(
            "type", "String",
            "description", "Imagen de la app en ECR Public, con su tag",
            "allowedPattern", IMAGE_PATTERN);
    Map<String, Object> step =
        Map.of(
            "action", "aws:runShellScript",
            "name", "deploy",
            "inputs", Map.of("timeoutSeconds", "900", "runCommand", commands));
    return Map.of(
        "schemaVersion", "2.2",
        "description", "Despliega la app con la imagen indicada y la deja lista detrás de Caddy",
        "parameters", Map.of("image", image),
        "mainSteps", List.of(step));
  }
}
