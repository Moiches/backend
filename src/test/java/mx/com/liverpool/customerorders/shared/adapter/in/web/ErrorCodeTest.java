package mx.com.liverpool.customerorders.shared.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import mx.com.liverpool.customerorders.contract.model.ErrorCodeDto;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Cada código de error que emite el servicio está documentado en {@code openapi.yaml}. */
class ErrorCodeTest {

  @ParameterizedTest
  @EnumSource(ErrorCode.class)
  void isDocumentedInTheContract(ErrorCode code) {
    assertThat(ErrorCodeDto.values()).extracting(ErrorCodeDto::getValue).contains(code.name());
  }
}
