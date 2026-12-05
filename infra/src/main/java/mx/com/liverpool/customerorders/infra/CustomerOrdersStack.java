package mx.com.liverpool.customerorders.infra;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import software.amazon.awscdk.Acknowledgment;
import software.amazon.awscdk.ArnComponents;
import software.amazon.awscdk.CfnOutput;
import software.amazon.awscdk.Fn;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.Tags;
import software.amazon.awscdk.Validations;
import software.amazon.awscdk.services.ec2.AmazonLinux2023ImageSsmParameterProps;
import software.amazon.awscdk.services.ec2.AmazonLinuxCpuType;
import software.amazon.awscdk.services.ec2.BlockDevice;
import software.amazon.awscdk.services.ec2.BlockDeviceVolume;
import software.amazon.awscdk.services.ec2.CfnEIP;
import software.amazon.awscdk.services.ec2.CfnInstance;
import software.amazon.awscdk.services.ec2.CfnLaunchTemplate;
import software.amazon.awscdk.services.ec2.CpuCredits;
import software.amazon.awscdk.services.ec2.EbsDeviceOptions;
import software.amazon.awscdk.services.ec2.EbsDeviceVolumeType;
import software.amazon.awscdk.services.ec2.IVpc;
import software.amazon.awscdk.services.ec2.Instance;
import software.amazon.awscdk.services.ec2.InstanceClass;
import software.amazon.awscdk.services.ec2.InstanceSize;
import software.amazon.awscdk.services.ec2.InstanceType;
import software.amazon.awscdk.services.ec2.MachineImage;
import software.amazon.awscdk.services.ec2.Peer;
import software.amazon.awscdk.services.ec2.Port;
import software.amazon.awscdk.services.ec2.SecurityGroup;
import software.amazon.awscdk.services.ec2.SubnetSelection;
import software.amazon.awscdk.services.ec2.SubnetType;
import software.amazon.awscdk.services.ec2.UserData;
import software.amazon.awscdk.services.ec2.Vpc;
import software.amazon.awscdk.services.ec2.VpcLookupOptions;
import software.amazon.awscdk.services.ecr.CfnPublicRepository;
import software.amazon.awscdk.services.iam.IOidcProvider;
import software.amazon.awscdk.services.iam.ManagedPolicy;
import software.amazon.awscdk.services.iam.OidcProviderNative;
import software.amazon.awscdk.services.iam.PolicyStatement;
import software.amazon.awscdk.services.iam.Role;
import software.amazon.awscdk.services.iam.ServicePrincipal;
import software.amazon.awscdk.services.iam.WebIdentityPrincipal;
import software.amazon.awscdk.services.ssm.CfnDocument;
import software.amazon.awscdk.services.ssm.IStringParameter;
import software.amazon.awscdk.services.ssm.SecureStringParameterAttributes;
import software.amazon.awscdk.services.ssm.StringParameter;
import software.constructs.Construct;

/**
 * La infraestructura de la demo en la nube (ADR-0015): una EC2 t4g.small con Docker en la VPC
 * por omisión, su Elastic IP, la imagen en ECR Public, el documento de Run Command que despliega
 * la app y el rol con que GitHub Actions publica y despliega.
 *
 * <p>Todo se queda en la capa gratuita o en lo que cubren los créditos: no hay NAT Gateway ni
 * balanceador, y los secretos viven en Parameter Store, que el stack solo lee.
 */
public class CustomerOrdersStack extends Stack {

  /** La región de todo el stack, la misma del cluster de Atlas. */
  public static final String REGION = "us-east-1";

  /** El repositorio de ECR Public con la imagen de la app. */
  public static final String REPOSITORY_NAME = "customer-orders";

  /** SecureString con la cadena de conexión a Atlas; se carga a mano con la CLI. */
  public static final String MONGODB_URI_PARAMETER = "/customer-orders/mongodb-uri";

  /** SecureString con la API key del API; se carga a mano con la CLI. */
  public static final String API_KEY_PARAMETER = "/customer-orders/api-key";

  /** La instancia a la que GitHub Actions manda el despliegue; la publica el stack. */
  public static final String INSTANCE_ID_PARAMETER = "/customer-orders/deploy/instance-id";

  /** El nombre con que se sirve la app; lo publica el stack para la prueba tras desplegar. */
  public static final String SITE_ADDRESS_PARAMETER = "/customer-orders/deploy/site-address";

  /** El rol de GitHub Actions; con nombre fijo, su ARN no cambia si el stack se recrea. */
  public static final String DEPLOY_ROLE_NAME = "customer-orders-github-deploy";

  /**
   * Contexto con el prefijo del sub de los tokens OIDC que GitHub firma para el repositorio que
   * despliega, como lo da {@code gh api repos/OWNER/REPO/actions/oidc/customization/sub}: {@code
   * repo:owner@id/repo@id} en los repositorios con el sub inmutable, que es el de los creados desde
   * el 15 de julio de 2026, y {@code repo:owner/repo} en los demás.
   */
  public static final String SUBJECT_PREFIX_CONTEXT = "githubSubjectPrefix";

  /** Contexto que indica si la cuenta ya tiene el proveedor OIDC de GitHub. */
  public static final String OIDC_PROVIDER_EXISTS_CONTEXT = "githubOidcProviderExists";

  /** Contexto opcional con un dominio propio; sin él, el nombre sale de sslip.io. */
  public static final String DOMAIN_CONTEXT = "domain";

  private static final String GITHUB_OIDC_HOST = "token.actions.githubusercontent.com";

  /** El prefijo del sub, con los IDs de la cuenta y del repositorio o sin ellos. */
  private static final Pattern GITHUB_SUBJECT_PREFIX =
      Pattern.compile("repo:[\\w.-]+(@\\d+)?/[\\w.-]+(@\\d+)?");

  private static final Pattern DOMAIN =
      Pattern.compile("([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63}");

  /** Un ID de VPC, subred o AMI como los que da AWS; los de relleno de CDK no lo cumplen. */
  private static final Pattern RESOURCE_ID = Pattern.compile("[a-z]+-[0-9a-f]{8}([0-9a-f]{9})?");

  /**
   * Arma el stack.
   *
   * @param scope la app de CDK
   * @param id el nombre del stack en CloudFormation
   * @param props la cuenta y la región, que deben ser concretas para buscar la VPC por omisión
   */
  public CustomerOrdersStack(Construct scope, String id, StackProps props) {
    super(scope, id, props);
    Tags.of(this).add("project", "customer-orders");

    CfnPublicRepository repository = imageRepository();
    Instance instance = instance();
    CfnEIP address =
        CfnEIP.Builder.create(this, "Address")
            .domain("vpc")
            .instanceId(instance.getInstanceId())
            .build();
    String siteAddress = siteAddress(address);

    CfnDocument deployDocument =
        CfnDocument.Builder.create(this, "DeployDocument")
            .name(DeployDocument.NAME)
            .documentType("Command")
            // Con nombre fijo, un cambio en el contenido crea otra versión del mismo documento.
            .updateMethod("NewVersion")
            .content(
                DeployDocument.content(siteAddress, MONGODB_URI_PARAMETER, API_KEY_PARAMETER))
            .build();
    List<StringParameter> deployTarget =
        List.of(
            published("InstanceIdParameter", INSTANCE_ID_PARAMETER, instance.getInstanceId()),
            published("SiteAddressParameter", SITE_ADDRESS_PARAMETER, siteAddress));
    Role deployRole = deployRole(repository, deployDocument, instance, deployTarget);

    output("Url", "https://" + siteAddress, "La URL pública de la app");
    output(
        "PublicIp",
        address.getAttrPublicIp(),
        "La Elastic IP; con un dominio propio, su registro A apunta aquí");
    output(
        "DeployRoleArn",
        deployRole.getRoleArn(),
        "Va en el secreto AWS_DEPLOY_ROLE_ARN del repositorio de GitHub");
    output("InstanceId", instance.getInstanceId(), "Para entrar con Session Manager");
  }

  private CfnPublicRepository imageRepository() {
    // Las claves van como las escribe CloudFormation: CDK no le da tipo a esta propiedad y pasa
    // tal cual lo que recibe, así que un RepositoryCatalogDataProperty saldría en camelCase.
    return CfnPublicRepository.Builder.create(this, "Repository")
        .repositoryName(REPOSITORY_NAME)
        .repositoryCatalogData(
            Map.of(
                "RepositoryDescription", "API de clientes y pedidos del reto técnico de Liverpool",
                "Architectures", List.of("ARM 64"),
                "OperatingSystems", List.of("Linux")))
        .build();
  }

  private Instance instance() {
    IVpc vpc =
        Vpc.fromLookup(this, "DefaultVpc", VpcLookupOptions.builder().isDefault(true).build());
    // Sin SSH: a la instancia se entra con Session Manager.
    SecurityGroup web =
        SecurityGroup.Builder.create(this, "WebSecurityGroup")
            .vpc(vpc)
            .description("Solo HTTP y HTTPS desde internet. Sin SSH: se entra con Session Manager")
            .allowAllOutbound(true)
            .build();
    web.addIngressRule(Peer.anyIpv4(), Port.tcp(80), "HTTP: reto ACME y paso a HTTPS");
    web.addIngressRule(Peer.anyIpv4(), Port.tcp(443), "HTTPS");

    Role role =
        Role.Builder.create(this, "InstanceRole")
            .assumedBy(new ServicePrincipal("ec2.amazonaws.com"))
            .description("Session Manager, Run Command y lectura de los dos secretos de la app")
            .managedPolicies(
                List.of(ManagedPolicy.fromAwsManagedPolicyName("AmazonSSMManagedInstanceCore")))
            .build();
    secret("MongoDbUri", MONGODB_URI_PARAMETER).grantRead(role);
    secret("ApiKey", API_KEY_PARAMETER).grantRead(role);

    Instance instance =
        Instance.Builder.create(this, "Instance")
            .vpc(vpc)
            .vpcSubnets(SubnetSelection.builder().subnetType(SubnetType.PUBLIC).build())
            .instanceType(InstanceType.of(InstanceClass.T4G, InstanceSize.SMALL))
            // La AMI queda fija en cdk.context.json: una AMI nueva no reemplaza la instancia sola.
            .machineImage(
                MachineImage.latestAmazonLinux2023(
                    AmazonLinux2023ImageSsmParameterProps.builder()
                        .cpuType(AmazonLinuxCpuType.ARM_64)
                        .cachedInContext(true)
                        .build()))
            // En el modo ilimitado, pasar de la línea base se cobra aparte.
            .creditSpecification(CpuCredits.STANDARD)
            .securityGroup(web)
            .role(role)
            .userData(UserData.custom(InstanceFiles.read("bootstrap.sh")))
            .userDataCausesReplacement(true)
            .blockDevices(
                List.of(
                    BlockDevice.builder()
                        .deviceName("/dev/xvda")
                        .volume(
                            BlockDeviceVolume.ebs(
                                8,
                                EbsDeviceOptions.builder()
                                    .volumeType(EbsDeviceVolumeType.GP3)
                                    .encrypted(true)
                                    .deleteOnTermination(true)
                                    .build()))
                        .build()))
            .build();
    CfnInstance cfnInstance = (CfnInstance) instance.getNode().getDefaultChild();
    requireImdsV2WithoutContainers(cfnInstance);
    acknowledgeLookupPlaceholders(vpc, cfnInstance);
    return instance;
  }

  /**
   * Sin {@code cdk.context.json}, la primera síntesis de {@code cdk deploy} lleva valores de
   * relleno de CDK en lugar de la VPC, la subred y la AMI, y la validación de CloudFormation los
   * rechaza antes de que la CLI vaya a buscar los reales (aws/aws-cdk#38989). Solo en ese caso se
   * reconocen esas tres reglas: la CLI vuelve a sintetizar con los valores reales y esa síntesis
   * se valida entera.
   */
  private void acknowledgeLookupPlaceholders(IVpc vpc, CfnInstance instance) {
    boolean placeholders =
        Stream.of(vpc.getVpcId(), instance.getSubnetId(), instance.getImageId())
            .anyMatch(id -> !RESOURCE_ID.matcher(id).matches());
    if (placeholders) {
      Validations.of(this)
          .acknowledge(
              lookupPlaceholder("E1151"), lookupPlaceholder("E1152"), lookupPlaceholder("E1154"));
    }
  }

  private static Acknowledgment lookupPlaceholder(String rule) {
    return Acknowledgment.builder()
        .id("CloudFormation-Validate::" + rule)
        .reason("Valor de relleno de una búsqueda que la CLI todavía no resuelve")
        .build();
  }

  /**
   * Exige IMDSv2 con un solo salto de red: el sistema llega a los metadatos, pero los contenedores,
   * que están un salto más lejos, no pueden tomar las credenciales del rol de la instancia.
   */
  private void requireImdsV2WithoutContainers(CfnInstance instance) {
    CfnLaunchTemplate metadataOptions =
        CfnLaunchTemplate.Builder.create(this, "InstanceMetadataOptions")
            .launchTemplateData(
                CfnLaunchTemplate.LaunchTemplateDataProperty.builder()
                    .metadataOptions(
                        CfnLaunchTemplate.MetadataOptionsProperty.builder()
                            .httpTokens("required")
                            .httpPutResponseHopLimit(1)
                            .build())
                    .build())
            .build();
    instance.setLaunchTemplate(
        CfnInstance.LaunchTemplateSpecificationProperty.builder()
            .launchTemplateId(metadataOptions.getRef())
            .version(metadataOptions.getAttrLatestVersionNumber())
            .build());
  }

  /** El dominio propio del contexto o, si no hay, el de sslip.io: 3.8.1.2 da 3-8-1-2.sslip.io. */
  private String siteAddress(CfnEIP address) {
    Object domain = getNode().tryGetContext(DOMAIN_CONTEXT);
    if (domain == null || domain.toString().isBlank()) {
      return Fn.join("-", Fn.split(".", address.getAttrPublicIp())) + ".sslip.io";
    }
    if (!DOMAIN.matcher(domain.toString()).matches()) {
      throw new IllegalArgumentException(
          "El contexto " + DOMAIN_CONTEXT + " no es un nombre de dominio válido: " + domain);
    }
    return domain.toString();
  }

  private Role deployRole(
      CfnPublicRepository repository,
      CfnDocument deployDocument,
      Instance instance,
      List<StringParameter> deployTarget) {
    // Solo los workflows de main del repositorio, y nada más, pueden tomar el rol. Con el sub
    // inmutable, un repositorio nuevo con el mismo nombre tendría otro ID y tampoco podría.
    Role role =
        Role.Builder.create(this, "GitHubDeployRole")
            .roleName(DEPLOY_ROLE_NAME)
            .description(
                "GitHub Actions publica la imagen y corre el documento de despliegue, desde main;"
                    + " no toca la infraestructura")
            .assumedBy(
                new WebIdentityPrincipal(
                    gitHubProvider().getOidcProviderArn(),
                    Map.of(
                        "StringEquals",
                        Map.of(
                            GITHUB_OIDC_HOST + ":aud",
                            "sts.amazonaws.com",
                            GITHUB_OIDC_HOST + ":sub",
                            gitHubSubjectPrefix() + ":ref:refs/heads/main"))))
            .build();

    role.addToPolicy(
        PolicyStatement.Builder.create()
            .sid("LogInToEcrPublic")
            .actions(List.of("ecr-public:GetAuthorizationToken", "sts:GetServiceBearerToken"))
            .resources(List.of("*"))
            .build());
    role.addToPolicy(
        PolicyStatement.Builder.create()
            .sid("PushTheImage")
            .actions(
                List.of(
                    "ecr-public:BatchCheckLayerAvailability",
                    "ecr-public:CompleteLayerUpload",
                    "ecr-public:DescribeRepositories",
                    "ecr-public:InitiateLayerUpload",
                    "ecr-public:PutImage",
                    "ecr-public:UploadLayerPart"))
            .resources(List.of(repository.getAttrArn()))
            .build());
    // El documento de despliegue en la instancia del stack; no AWS-RunShellScript, que correría
    // cualquier comando como root.
    role.addToPolicy(
        PolicyStatement.Builder.create()
            .sid("RunTheDeployDocument")
            .actions(List.of("ssm:SendCommand"))
            .resources(
                List.of(
                    arn("ssm", "document", deployDocument.getRef()),
                    arn("ec2", "instance", instance.getInstanceId())))
            .build());
    role.addToPolicy(
        PolicyStatement.Builder.create()
            .sid("FollowTheDeployment")
            .actions(List.of("ssm:GetCommandInvocation", "ssm:ListCommandInvocations"))
            .resources(List.of("*"))
            .build());
    deployTarget.forEach(parameter -> parameter.grantRead(role));
    return role;
  }

  /**
   * El proveedor OIDC de GitHub. Solo puede haber uno por cuenta: si ya existe, se usa ese, y su
   * ARN se arma con la cuenta del stack, sin escribir el ID de la cuenta en el repositorio.
   *
   * <p>El contexto llega como booleano desde {@code cdk.json} y como texto desde {@code -c}.
   */
  private IOidcProvider gitHubProvider() {
    Object exists = getNode().tryGetContext(OIDC_PROVIDER_EXISTS_CONTEXT);
    if (Boolean.parseBoolean(String.valueOf(exists))) {
      return OidcProviderNative.fromOidcProviderArn(
          this,
          "GitHubOidcProvider",
          Stack.of(this)
              .formatArn(
                  ArnComponents.builder()
                      .service("iam")
                      .region("")
                      .resource("oidc-provider")
                      .resourceName(GITHUB_OIDC_HOST)
                      .build()));
    }
    return OidcProviderNative.Builder.create(this, "GitHubOidcProvider")
        .url("https://" + GITHUB_OIDC_HOST)
        .clientIds(List.of("sts.amazonaws.com"))
        .build();
  }

  private String gitHubSubjectPrefix() {
    Object prefix = getNode().tryGetContext(SUBJECT_PREFIX_CONTEXT);
    if (prefix == null || !GITHUB_SUBJECT_PREFIX.matcher(prefix.toString()).matches()) {
      throw new IllegalArgumentException(
          "Falta el contexto "
              + SUBJECT_PREFIX_CONTEXT
              + " con el prefijo del sub de GitHub, como repo:owner@id/repo@id; lo da gh api"
              + " repos/OWNER/REPO/actions/oidc/customization/sub");
    }
    return prefix.toString();
  }

  private IStringParameter secret(String id, String name) {
    return StringParameter.fromSecureStringParameterAttributes(
        this, id, SecureStringParameterAttributes.builder().parameterName(name).build());
  }

  private StringParameter published(String id, String name, String value) {
    return StringParameter.Builder.create(this, id)
        .parameterName(name)
        .stringValue(value)
        .description("Lo publica el stack de CDK para el job de despliegue de GitHub Actions")
        .build();
  }

  private String arn(String service, String resource, String resourceName) {
    return formatArn(
        ArnComponents.builder()
            .service(service)
            .resource(resource)
            .resourceName(resourceName)
            .build());
  }

  private void output(String id, String value, String description) {
    CfnOutput.Builder.create(this, id).value(value).description(description).build();
  }
}
