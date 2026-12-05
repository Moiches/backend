package mx.com.liverpool.customerorders.infra;

import software.amazon.awscdk.App;
import software.amazon.awscdk.Environment;
import software.amazon.awscdk.StackProps;

/** Punto de entrada que corre {@code cdk synth} y {@code cdk deploy} (ver {@code cdk.json}). */
public final class InfraApp {

  private InfraApp() {}

  /**
   * Arma el stack en la cuenta de las credenciales de la CLI de AWS, siempre en us-east-1.
   *
   * @param args no se usan
   */
  public static void main(String[] args) {
    App app = new App();
    new CustomerOrdersStack(
        app,
        "CustomerOrders",
        StackProps.builder()
            .env(
                Environment.builder()
                    .account(System.getenv("CDK_DEFAULT_ACCOUNT"))
                    .region(CustomerOrdersStack.REGION)
                    .build())
            .description(
                "Demo de customer-orders: EC2 t4g.small con Docker y Caddy, imagen en ECR Public"
                    + " y despliegue con Run Command desde GitHub Actions")
            .build());
    app.synth();
  }
}
