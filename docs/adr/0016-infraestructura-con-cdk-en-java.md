# La infraestructura de AWS se crea con CDK en Java

Los recursos de AWS del [ADR-0015](0015-ec2-con-docker-y-atlas-free.md) se crean con un stack de AWS CDK escrito en Java, en `infra/`, un proyecto Maven aparte de la aplicación. Quien administra la cuenta lo despliega desde su máquina con `cdk deploy`. GitHub Actions no toca la infraestructura: solo publica la imagen y despliega la app con Run Command. CloudFormation guarda el estado del stack y no cobra nada extra por los recursos de AWS.

## Opciones consideradas

- Terraform: no crea nada extra en la cuenta, pero hay que cuidar su archivo de estado, que guarda en texto plano los secretos que maneje, y suma un segundo lenguaje al repo.
- CloudFormation en YAML: no pide bootstrap ni Node.js, pero las políticas de IAM se escriben a mano y el template no se prueba con JUnit.
- Crear los recursos a mano en la consola: no pide herramientas nuevas, pero no se puede repetir ni revisar en un PR, y al final hay que acordarse de borrar cada recurso.

## Consecuencias

- `infra/` usa el JDK 21 y el Maven Wrapper del repo, pero no entra en el build de la aplicación: `./mvnw verify` y el arranque local siguen sin pedir Node.js ni CDK.
- CDK pide Node.js 22 o posterior aunque el stack esté en Java: lo usan la CLI y también la librería, así que las pruebas de `infra/` lo necesitan.
- Las pruebas del stack usan JUnit y las aserciones de CDK sobre el template, y corren en un job aparte de CI cuando cambia `infra/`, sin credenciales de AWS. Fallan si aparece un NAT Gateway o un balanceador, si el grupo de seguridad abre otro puerto además del 80 y el 443, si la instancia sale del modo estándar de CPU o si su disco no se borra con ella. Así la capa gratuita también tiene pruebas. También fallan si el rol de GitHub Actions puede algo más que publicar la imagen y correr el documento de despliegue.
- `cdk.json` lleva las banderas recomendadas de la versión de CDK. Una de ellas vuelve errores los hallazgos de la validación de CloudFormation que CDK corre en cada síntesis, y en las pruebas ya encontró un error real. Por un bug abierto de CDK ([aws/aws-cdk#38989](https://github.com/aws/aws-cdk/issues/38989)), la primera síntesis sin `cdk.context.json` fallaría con los valores de relleno de la VPC y la AMI. Por eso el stack reconoce esas tres reglas de formato, y solo mientras los valores son de relleno.
- El stack usa la VPC por omisión de la cuenta, porque la construcción `Vpc` de CDK crea por omisión un NAT Gateway en cada zona.
- La cuenta sale de las credenciales de la CLI y la región queda fija en us-east-1. `cdk.context.json` no se sube al repo, que es público, porque guarda el ID de la cuenta al buscar la VPC por omisión.
- Si la cuenta ya tiene el proveedor OIDC de GitHub, el stack lo reutiliza en vez de crear otro.
- `cdk bootstrap` se corre una vez en us-east-1. Crea el stack `CDKToolkit`, con un bucket de S3, un repositorio de ECR y roles; el bucket gasta centavos de créditos.
- CloudFormation no crea parámetros SecureString, así que `MONGODB_URI` y la API key se cargan a mano con la CLI antes de desplegar. Las alertas de AWS Budgets tampoco van en el stack: se crean antes que todo y siguen activas mientras se borra.
- Como GitHub Actions no despliega infraestructura, su rol no tiene permisos de CloudFormation ni de IAM. Solo publica la imagen y corre en la instancia del stack un documento de Run Command del mismo stack, `customer-orders-deploy`, no comandos cualesquiera. El documento escribe en la instancia Compose, Caddy y el script de despliegue, y solo acepta imágenes de ECR Public. Esos archivos viven en el stack, así que un cambio en ellos llega con `cdk deploy`; un merge a `main` solo cambia la imagen.
- Al terminar la evaluación, `cdk destroy` borra de una vez lo que cobra: la instancia, su disco y la Elastic IP. Antes se borra el repositorio de ECR Public con sus imágenes, porque CloudFormation no borra un repositorio que tiene imágenes. Después se borran el stack `CDKToolkit` y su bucket, que hay que vaciar antes, y los dos parámetros. Los pasos están en la [guía de despliegue](../despliegue.md#al-terminar-la-evaluación).
