package mx.com.liverpool.customerorders.shared.adapter.in.web;

import com.atlassian.oai.validator.OpenApiInteractionValidator;
import com.atlassian.oai.validator.mockmvc.OpenApiValidationMatchers;
import com.atlassian.oai.validator.report.LevelResolver;
import com.atlassian.oai.validator.report.ValidationReport;
import org.springframework.test.web.servlet.ResultMatcher;

/**
 * Revisa una solicitud de MockMvc y su respuesta contra el contrato {@code openapi.yaml}.
 *
 * <p>Así, las pruebas web fallan si el servicio responde un estado, un encabezado o un cuerpo
 * que el contrato no documenta.
 */
public final class OpenApiContract {

  private static final String SPECIFICATION = "static/openapi.yaml";

  private static final OpenApiInteractionValidator REQUEST_AND_RESPONSE =
      OpenApiInteractionValidator.createForSpecificationUrl(SPECIFICATION).build();

  private static final OpenApiInteractionValidator RESPONSE_ONLY =
      OpenApiInteractionValidator.createForSpecificationUrl(SPECIFICATION)
          .withLevelResolver(
              LevelResolver.create()
                  .withLevel("validation.request", ValidationReport.Level.IGNORE)
                  .build())
          .build();

  private OpenApiContract() {}

  /**
   * Exige que la solicitud y la respuesta cumplan el contrato.
   *
   * @return el verificador para {@code andExpect}
   */
  public static ResultMatcher matchesContract() {
    return OpenApiValidationMatchers.openApi().isValid(REQUEST_AND_RESPONSE);
  }

  /**
   * Exige que la respuesta cumpla el contrato, sin revisar la solicitud. Sirve para las
   * solicitudes que no cumplen el contrato a propósito, como las de datos inválidos.
   *
   * @return el verificador para {@code andExpect}
   */
  public static ResultMatcher responseMatchesContract() {
    return OpenApiValidationMatchers.openApi().isValid(RESPONSE_ONLY);
  }
}
