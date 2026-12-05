package mx.com.liverpool.customerorders.infra;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * El documento de despliegue escribe cada archivo de la instancia tal cual y solo acepta imágenes
 * de ECR Public, sin que el parámetro pueda colar comandos.
 */
class DeployDocumentTest {

  private final List<String> commands =
      commands(DeployDocument.content("pedidos.example.com", "/app/uri", "/app/key"));

  @Test
  void writesEachFileWithItsContent() {
    for (String file : DeployDocument.FILES) {
      int start = commands.indexOf("cat > " + file + " <<'" + DeployDocument.END_OF_FILE + "'");
      assertThat(start).as("el comando que escribe %s", file).isNotNegative();
      int end = commands.subList(start, commands.size()).indexOf(DeployDocument.END_OF_FILE);

      assertThat(String.join("\n", commands.subList(start + 1, start + end)) + "\n")
          .isEqualTo(InstanceFiles.read(file));
    }
  }

  @Test
  void runsTheDeployScriptWithTheImageTheSiteAndTheSecrets() {
    assertThat(commands)
        .startsWith("set -eu", "install -d -m 755 /opt/customer-orders", "cd /opt/customer-orders")
        .contains(
            "export APP_IMAGE='{{ image }}'",
            "export SITE_ADDRESS='pedidos.example.com'",
            "export MONGODB_URI_PARAMETER='/app/uri'",
            "export API_KEY_PARAMETER='/app/key'")
        .endsWith("exec bash deploy.sh");
  }

  @Test
  void noFileEndsTheHereDocumentEarlyNorUsesRunCommandParameters() {
    for (String file : DeployDocument.FILES) {
      String content = InstanceFiles.read(file);

      assertThat(content.lines()).as(file).doesNotContain(DeployDocument.END_OF_FILE);
      assertThat(content).as(file).doesNotContain("{{");
    }
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "public.ecr.aws/a1b2c3d4/customer-orders:0f114b5c2d9e8a7f6b5c4d3e2f1a0b9c8d7e6f5a",
        "public.ecr.aws/a1b2c3d4/customer-orders:latest"
      })
  void acceptsImagesFromEcrPublicWithTheirTag(String image) {
    assertThat(image).matches(DeployDocument.IMAGE_PATTERN);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "docker.io/library/customer-orders:latest",
        "public.ecr.aws/a1b2c3d4/customer-orders",
        "public.ecr.aws/a1b2c3d4/customer-orders:latest'; reboot; echo '",
        "public.ecr.aws/a1b2c3d4/customer-orders:$(reboot)"
      })
  void rejectsAnyOtherImage(String image) {
    assertThat(image).doesNotMatch(DeployDocument.IMAGE_PATTERN);
  }

  @SuppressWarnings("unchecked")
  private static List<String> commands(Map<String, Object> content) {
    Map<String, Object> step = ((List<Map<String, Object>>) content.get("mainSteps")).get(0);
    return (List<String>) ((Map<String, Object>) step.get("inputs")).get("runCommand");
  }
}
