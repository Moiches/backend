package mx.com.liverpool.customerorders.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import software.amazon.awscdk.App;
import software.amazon.awscdk.AppProps;
import software.amazon.awscdk.Environment;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.assertions.Match;
import software.amazon.awscdk.assertions.Template;

/**
 * El template del stack, sintetizado con el contexto de {@code cdk.json} y sin credenciales de AWS:
 * la VPC por omisión y la AMI salen de búsquedas de prueba, con IDs de formato real.
 *
 * <p>Cuidan la capa gratuita y los permisos (ADR-0016): fallan si aparece algo que cobre por hora,
 * si el grupo de seguridad abre otro puerto, si la instancia sale del modo estándar de CPU, si el
 * disco sobrevive a la instancia o si GitHub Actions gana permisos sobre la infraestructura. Cada
 * síntesis pasa además por la validación de CloudFormation que trae CDK.
 */
class CustomerOrdersStackTest {

  private static final String ACCOUNT = "123456789012";

  /**
   * Lo que {@code cdk deploy} busca en la cuenta y guarda en cdk.context.json: la VPC por omisión y
   * la AMI, con IDs de prueba que tienen el formato real.
   */
  private static final Map<String, Object> LOOKUPS =
      Map.of(
          "vpc-provider:account="
              + ACCOUNT
              + ":filter.isDefault=true:region=us-east-1:returnAsymmetricSubnets=true",
          Map.of(
              "vpcId", "vpc-0a1b2c3d4e5f67890",
              "vpcCidrBlock", "172.31.0.0/16",
              "ownerAccountId", ACCOUNT,
              "availabilityZones", List.of(),
              "subnetGroups",
              List.of(
                  Map.of(
                      "name", "Public",
                      "type", "Public",
                      "subnets",
                      List.of(
                          subnet("subnet-0a1b2c3d4e5f67890", "us-east-1a", "172.31.0.0/20"),
                          subnet("subnet-0b1c2d3e4f5a67890", "us-east-1b", "172.31.16.0/20"))))),
          "ssm:account="
              + ACCOUNT
              + ":parameterName=/aws/service/ami-amazon-linux-latest/al2023-ami-kernel-6.1-arm64"
              + ":region=us-east-1",
          "ami-0a1b2c3d4e5f67890");

  private static final ObjectMapper JSON = new ObjectMapper();

  private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {};

  private static Template template;

  @BeforeAll
  static void synthesizeLikeCdkDeployAfterTheLookups() {
    template = synthesize(Map.of());
  }

  @Test
  void theFirstCdkDeployAsksForTheVpcAndTheAmiInsteadOfFailingValidation() {
    // Sin cdk.context.json, CDK sintetiza con valores de relleno y la CLI va a buscar los reales.
    App app = app(Map.of());
    stack(app);

    Path assembly = Path.of(app.synth().getDirectory());

    // Justo las búsquedas que estas pruebas siembran ya hechas.
    assertThat(missingLookups(assembly)).containsExactlyInAnyOrderElementsOf(LOOKUPS.keySet());
  }

  @Test
  void createsNoNatGatewayNorLoadBalancerNorOtherPaidExtras() {
    template.resourceCountIs("AWS::EC2::NatGateway", 0);
    template.resourceCountIs("AWS::ElasticLoadBalancingV2::LoadBalancer", 0);
    template.resourceCountIs("AWS::ElasticLoadBalancing::LoadBalancer", 0);
    // La VPC por omisión ya existe; una VPC nueva de CDK traería un NAT Gateway por zona.
    template.resourceCountIs("AWS::EC2::VPC", 0);
    template.resourceCountIs("AWS::SecretsManager::Secret", 0);
    template.resourceCountIs("AWS::KMS::Key", 0);
    template.resourceCountIs("AWS::EC2::Instance", 1);
    template.resourceCountIs("AWS::EC2::EIP", 1);
  }

  @Test
  void opensOnlyPorts80And443() {
    Map<String, Object> group = properties(single("AWS::EC2::SecurityGroup", Map.of()));

    assertThat(list(group.get("SecurityGroupIngress")))
        .extracting(
            rule ->
                rule.get("IpProtocol")
                    + " "
                    + port(rule.get("FromPort"))
                    + "-"
                    + port(rule.get("ToPort"))
                    + " "
                    + rule.get("CidrIp"))
        .containsExactlyInAnyOrder("tcp 80-80 0.0.0.0/0", "tcp 443-443 0.0.0.0/0");
    template.resourceCountIs("AWS::EC2::SecurityGroupIngress", 0);
  }

  @Test
  void keepsTheInstanceInTheStandardCpuMode() {
    template.hasResourceProperties(
        "AWS::EC2::Instance",
        Map.of(
            "InstanceType", "t4g.small",
            "CreditSpecification", Map.of("CPUCredits", "standard")));
  }

  @Test
  void deletesTheDiskWithTheInstance() {
    template.hasResourceProperties(
        "AWS::EC2::Instance",
        Map.of(
            "BlockDeviceMappings",
            List.of(
                Map.of(
                    "DeviceName",
                    "/dev/xvda",
                    "Ebs",
                    Map.of(
                        "DeleteOnTermination", true,
                        "Encrypted", true,
                        "VolumeSize", 8,
                        "VolumeType", "gp3")))));
  }

  @Test
  void entersOnlyWithSessionManager() {
    template.hasResourceProperties("AWS::EC2::Instance", Map.of("KeyName", Match.absent()));

    assertThat(json(properties(instanceRole()).get("ManagedPolicyArns")))
        .contains("AmazonSSMManagedInstanceCore");
  }

  @Test
  void keepsTheContainersAwayFromTheInstanceCredentials() {
    template.hasResourceProperties(
        "AWS::EC2::LaunchTemplate",
        Map.of(
            "LaunchTemplateData",
            Map.of(
                "MetadataOptions",
                Map.of("HttpTokens", "required", "HttpPutResponseHopLimit", 1))));
    String launchTemplate = single("AWS::EC2::LaunchTemplate", Map.of()).getKey();
    template.hasResourceProperties(
        "AWS::EC2::Instance",
        Map.of(
            "LaunchTemplate",
            Map.of("LaunchTemplateId", Map.of("Ref", launchTemplate))));
  }

  @Test
  void theInstanceOnlyReadsTheTwoSecrets() {
    List<Map<String, Object>> statements = statementsOf(instanceRole().getKey());

    assertThat(statements)
        .flatExtracting(CustomerOrdersStackTest::actions)
        .allMatch(action -> action.startsWith("ssm:GetParameter")
            || action.equals("ssm:DescribeParameters"));
    assertThat(statements)
        .flatExtracting(CustomerOrdersStackTest::resources)
        .containsExactlyInAnyOrder(
            "arn:aws:ssm:us-east-1:" + ACCOUNT + ":parameter/customer-orders/mongodb-uri",
            "arn:aws:ssm:us-east-1:" + ACCOUNT + ":parameter/customer-orders/api-key");
  }

  @Test
  void onlyMainOfTheRepositoryCanTakeTheDeployRole() {
    List<Map<String, Object>> trust =
        list(path(properties(deployRole()), "AssumeRolePolicyDocument", "Statement"));

    assertThat(trust).hasSize(1);
    // El repositorio firma con el sub inmutable, que lleva los IDs de la cuenta y del repositorio.
    assertThat(trust.get(0))
        .containsEntry("Action", "sts:AssumeRoleWithWebIdentity")
        .containsEntry(
            "Condition",
            Map.of(
                "StringEquals",
                Map.of(
                    "token.actions.githubusercontent.com:aud", "sts.amazonaws.com",
                    "token.actions.githubusercontent.com:sub",
                    "repo:Moiches@69322296/backend@1483876569:ref:refs/heads/main")));
  }

  @Test
  void acceptsTheNameBasedSubjectOfOlderRepositories() {
    // Los repositorios creados antes del 15 de julio de 2026 firman sin IDs, salvo que se cambien.
    Template nameBased =
        synthesize(Map.of(CustomerOrdersStack.SUBJECT_PREFIX_CONTEXT, "repo:octo-org/octo-repo"));

    nameBased.hasResourceProperties(
        "AWS::IAM::Role",
        Map.of(
            "RoleName",
            CustomerOrdersStack.DEPLOY_ROLE_NAME,
            "AssumeRolePolicyDocument",
            Map.of(
                "Statement",
                List.of(
                    Map.of(
                        "Condition",
                        Map.of(
                            "StringEquals",
                            Map.of(
                                "token.actions.githubusercontent.com:sub",
                                "repo:octo-org/octo-repo:ref:refs/heads/main")))))));
  }

  @Test
  void gitHubOnlyPublishesTheImageAndRunsTheDeployDocument() {
    List<Map<String, Object>> statements = statementsOf(deployRole().getKey());

    assertThat(statements)
        .flatExtracting(CustomerOrdersStackTest::actions)
        .containsExactlyInAnyOrder(
            "ecr-public:GetAuthorizationToken",
            "sts:GetServiceBearerToken",
            "ecr-public:BatchCheckLayerAvailability",
            "ecr-public:CompleteLayerUpload",
            "ecr-public:DescribeRepositories",
            "ecr-public:InitiateLayerUpload",
            "ecr-public:PutImage",
            "ecr-public:UploadLayerPart",
            "ssm:SendCommand",
            "ssm:GetCommandInvocation",
            "ssm:ListCommandInvocations",
            "ssm:DescribeParameters",
            "ssm:GetParameter",
            "ssm:GetParameterHistory",
            "ssm:GetParameters");
    assertThat(statements)
        .filteredOn(statement -> actions(statement).contains("ssm:SendCommand"))
        .flatExtracting(CustomerOrdersStackTest::resources)
        .satisfiesExactlyInAnyOrder(
            arn -> assertThat(arn).contains(":document/").doesNotContain("AWS-RunShellScript"),
            arn -> assertThat(arn).contains(":instance/"));
  }

  @Test
  void reusesTheGitHubProviderTheAccountAlreadyHas() {
    template.resourceCountIs("AWS::IAM::OIDCProvider", 0);

    assertThat(json(path(properties(deployRole()), "AssumeRolePolicyDocument", "Statement")))
        .contains(":iam::" + ACCOUNT + ":oidc-provider/token.actions.githubusercontent.com");
  }

  @Test
  void createsTheGitHubProviderWhenTheAccountHasNone() {
    // Como llega con cdk deploy -c githubOidcProviderExists=false: texto, no booleano.
    Template withoutProvider =
        synthesize(Map.of(CustomerOrdersStack.OIDC_PROVIDER_EXISTS_CONTEXT, "false"));

    withoutProvider.hasResourceProperties(
        "AWS::IAM::OIDCProvider",
        Map.of(
            "Url", "https://token.actions.githubusercontent.com",
            "ClientIdList", List.of("sts.amazonaws.com")));
  }

  @Test
  void servesTheAppOnTheSslipIoNameOfTheElasticIp() {
    String url = json(template.findOutputs("Url").get("Url").get("Value"));

    assertThat(url).contains("https://", "Fn::Split", "PublicIp", ".sslip.io");
  }

  @Test
  void servesTheAppOnItsOwnDomainWhenThereIsOne() {
    Template withDomain =
        synthesize(Map.of(CustomerOrdersStack.DOMAIN_CONTEXT, "pedidos.example.com"));

    withDomain.hasOutput("Url", Map.of("Value", "https://pedidos.example.com"));
  }

  @Test
  void rejectsDomainsThatAreNotDomains() {
    assertThatThrownBy(
            () -> synthesize(Map.of(CustomerOrdersStack.DOMAIN_CONTEXT, "x'; reboot; echo '")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining(CustomerOrdersStack.DOMAIN_CONTEXT);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        // El repositorio sin el prefijo repo:, como iba antes en cdk.json.
        "Moiches/backend",
        // El sub completo en vez del prefijo.
        "repo:Moiches@69322296/backend@1483876569:ref:refs/heads/main"
      })
  void requiresTheSubjectPrefixGitHubReports(String prefix) {
    assertThatThrownBy(
            () -> synthesize(Map.of(CustomerOrdersStack.SUBJECT_PREFIX_CONTEXT, prefix)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining(CustomerOrdersStack.SUBJECT_PREFIX_CONTEXT);
  }

  @Test
  void theDeployDocumentOnlyAcceptsImagesFromEcrPublic() {
    template.hasResourceProperties(
        "AWS::SSM::Document",
        Map.of(
            "Name", DeployDocument.NAME,
            "DocumentType", "Command",
            "UpdateMethod", "NewVersion",
            "Content",
            Map.of(
                "parameters",
                Map.of("image", Map.of("allowedPattern", DeployDocument.IMAGE_PATTERN)))));
  }

  @Test
  void publishesTheDeployTargetForGitHubActions() {
    String instance = single("AWS::EC2::Instance", Map.of()).getKey();

    template.hasResourceProperties(
        "AWS::SSM::Parameter",
        Map.of(
            "Name", CustomerOrdersStack.INSTANCE_ID_PARAMETER,
            "Type", "String",
            "Value", Map.of("Ref", instance)));
    template.hasResourceProperties(
        "AWS::SSM::Parameter",
        Map.of("Name", CustomerOrdersStack.SITE_ADDRESS_PARAMETER, "Type", "String"));
  }

  /** Sintetiza como {@code cdk deploy} con las búsquedas hechas, más el contexto dado. */
  private static Template synthesize(Map<String, Object> extraContext) {
    Map<String, Object> context = new HashMap<>(LOOKUPS);
    context.putAll(extraContext);
    App app = app(context);
    CustomerOrdersStack stack = stack(app);

    Path assembly = Path.of(app.synth().getDirectory());

    assertThat(missingLookups(assembly)).as("búsquedas sin valor de prueba").isEmpty();
    return Template.fromJSON(
        JSON.convertValue(readJson(assembly.resolve(stack.getTemplateFile())), MAP));
  }

  /** Las búsquedas que quedaron pendientes, como las lee la CLI en el manifest.json. */
  private static List<String> missingLookups(Path assembly) {
    List<String> keys = new ArrayList<>();
    readJson(assembly.resolve("manifest.json"))
        .path("missing")
        .forEach(lookup -> keys.add(lookup.path("key").asText()));
    return keys;
  }

  private static App app(Map<String, Object> context) {
    Map<String, Object> all = new HashMap<>(cdkJsonContext());
    all.putAll(context);
    return new App(AppProps.builder().context(all).build());
  }

  private static CustomerOrdersStack stack(App app) {
    return new CustomerOrdersStack(
        app,
        "CustomerOrders",
        StackProps.builder()
            .env(
                Environment.builder()
                    .account(ACCOUNT)
                    .region(CustomerOrdersStack.REGION)
                    .build())
            .build());
  }

  private static Map<String, Object> subnet(String id, String zone, String cidr) {
    return Map.of(
        "subnetId", id,
        "availabilityZone", zone,
        "cidr", cidr,
        "routeTableId", "rtb-0a1b2c3d4e5f67890");
  }

  /** El contexto de cdk.json con las banderas de CDK, como lo recibe {@code cdk deploy}. */
  private static Map<String, Object> cdkJsonContext() {
    return JSON.convertValue(readJson(Path.of("cdk.json")).get("context"), MAP);
  }

  private static JsonNode readJson(Path file) {
    try {
      return JSON.readTree(file.toFile());
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static Map.Entry<String, Map<String, Object>> single(String type, Map<String, ?> props) {
    Map<String, Map<String, Object>> resources = template.findResources(type, props);
    assertThat(resources).as("recursos %s", type).hasSize(1);
    return resources.entrySet().iterator().next();
  }

  private static Map.Entry<String, Map<String, Object>> instanceRole() {
    return single(
        "AWS::IAM::Role",
        Map.of(
            "Properties",
            Map.of(
                "AssumeRolePolicyDocument",
                Map.of(
                    "Statement",
                    List.of(Map.of("Principal", Map.of("Service", "ec2.amazonaws.com")))))));
  }

  private static Map.Entry<String, Map<String, Object>> deployRole() {
    return single(
        "AWS::IAM::Role",
        Map.of("Properties", Map.of("RoleName", CustomerOrdersStack.DEPLOY_ROLE_NAME)));
  }

  /** Las sentencias de las políticas en línea del rol, que CDK crea como AWS::IAM::Policy. */
  private static List<Map<String, Object>> statementsOf(String role) {
    return template
        .findResources(
            "AWS::IAM::Policy",
            Map.of("Properties", Map.of("Roles", List.of(Map.of("Ref", role)))))
        .values()
        .stream()
        .flatMap(
            policy -> list(path(properties(policy), "PolicyDocument", "Statement")).stream())
        .toList();
  }

  private static List<String> actions(Map<String, Object> statement) {
    return strings(statement.get("Action"));
  }

  /** Los recursos de la sentencia: un ARN fijo tal cual y uno armado con Fn::Join en JSON. */
  private static List<String> resources(Map<String, Object> statement) {
    Object resource = statement.get("Resource");
    List<?> all = resource instanceof List<?> many ? many : List.of(resource);
    return all.stream().map(arn -> arn instanceof String text ? text : json(arn)).toList();
  }

  private static List<String> strings(Object value) {
    List<?> all = value instanceof List<?> many ? many : List.of(value);
    return all.stream().map(Object::toString).toList();
  }

  private static Map<String, Object> properties(Map.Entry<String, Map<String, Object>> resource) {
    return properties(resource.getValue());
  }

  private static Map<String, Object> properties(Map<String, Object> resource) {
    return map(resource.get("Properties"));
  }

  private static Object path(Map<String, Object> root, String... keys) {
    Object current = root;
    for (String key : keys) {
      current = map(current).get(key);
    }
    return current;
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> map(Object value) {
    return (Map<String, Object>) value;
  }

  @SuppressWarnings("unchecked")
  private static List<Map<String, Object>> list(Object value) {
    return (List<Map<String, Object>>) value;
  }

  private static int port(Object value) {
    return ((Number) value).intValue();
  }

  private static String json(Object value) {
    try {
      return JSON.writeValueAsString(value);
    } catch (JsonProcessingException e) {
      throw new IllegalStateException(e);
    }
  }
}
