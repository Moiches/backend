# Despliegue en AWS

La demo en la nube corre en una EC2 con Docker Compose y Caddy, con Atlas Free como base ([ADR-0015](adr/0015-ec2-con-docker-y-atlas-free.md)). El stack de CDK en Java de `infra/` crea la infraestructura ([ADR-0016](adr/0016-infraestructura-con-cdk-en-java.md)). Esta guía es para quien administra la cuenta de AWS: crea todo una vez y después cada merge a `main` despliega solo. Todo va en us-east-1. Los comandos de cada sección comparten variables, así que van en una misma terminal.

## Lo que hace falta

- La CLI de AWS v2, con credenciales de administrador de la cuenta.
- Node.js 22 o posterior y la CLI de CDK:

```powershell
npm install -g aws-cdk
```

- El JDK 21. Maven no, porque `infra/` usa el Maven Wrapper del repo.
- La CLI de GitHub (`gh`), o la web del repo, para guardar el secreto del despliegue.

## 1. Atlas Free

1. Crea un proyecto solo para la demo, como `customer-orders`. Atlas permite un cluster Free por proyecto, y los usuarios y el acceso de red valen para todo el proyecto.
2. En ese proyecto, crea un cluster Free en AWS, región us-east-1, sin los datos de ejemplo. Si Atlas ofrece crear un usuario y agregar tu IP por ti, no lo aceptes: ese usuario tendría más permisos de los que necesita la app.
3. En *Database & Network Access*, crea dos usuarios con *Autogenerate Secure Password*. Esas contraseñas no traen caracteres que haya que escapar en la cadena de conexión. Los permisos van en *Specific Privileges*, no en *Built-in Role*, cuyos roles valen para todas las bases:
   - `customer-orders-app`, para la app, con `readWrite` solo sobre la base `customer_orders`;
   - otro para quien evalúa, con `read` sobre `customer_orders`. Se borra al terminar la evaluación.
4. En *IP Access List*, permite `0.0.0.0/0`, sin marcar la entrada como temporal. Es deuda aceptada en el ADR-0015.
5. En el cluster, *Connect* y *Drivers* dan la cadena de conexión. Cambia `<db_username>` y `<db_password>` por el usuario de la app y su contraseña, y agrega la base después de `.mongodb.net/`: `...mongodb.net/customer_orders?retryWrites=true&w=majority&appName=customer-orders`. Sin la base, la app escribiría en la base `test`.

Lo primero que se prueba es el autocompletado de la búsqueda en Atlas Free. Levanta la app en local contra Atlas; la cadena se captura sin que quede en el historial de la terminal:

```powershell
$env:MONGODB_URI = [Net.NetworkCredential]::new('', (Read-Host -AsSecureString 'Cadena de Atlas')).Password
```

```powershell
$env:API_KEY = 'demo-api-key-local-only'
```

Si Docker Compose ya ocupa el puerto 8080, la app usa otro:

```powershell
$env:PORT = '8081'
```

```powershell
./mvnw spring-boot:run
```

Al arrancar, la app sincroniza los pedidos y crea los índices de búsqueda. En Atlas Free los índices tardan unos segundos más en quedar listos, y la app espera hasta 2 minutos. Después se prueban los casos de la [sección 6 del plan](plan.md#6-búsqueda-flexible) contra la app en local. Si el autocompletado no responde en Free, el respaldo es Atlas Flex.

## 2. Alertas de AWS Budgets

Antes de crear recursos, crea las dos alertas del [ADR-0015](adr/0015-ec2-con-docker-y-atlas-free.md). Van con la CLI por dos razones: la plantilla de gasto cero de la consola no dice si cuenta los créditos, y la consola solo ofrece valores de etiqueta que ya tienen costos, así que no puede filtrar por el stack antes de que exista.

Primero, en *Billing and Cost Management → Cost allocation tags*, activa la etiqueta `project`. El stack se la pone a todos sus recursos, y AWS tarda hasta 24 horas en empezar a usarla.

```powershell
$account = aws sts get-caller-identity --query Account --output text
```

```powershell
$email = Read-Host 'Correo para las alertas'
```

La alerta de gasto cero abarca toda la cuenta y cuenta los créditos: avisa en cuanto algo se vaya a cobrar a la tarjeta, y no desde el primer día por la IPv4.

```powershell
aws budgets create-budget --account-id $account --budget 'BudgetName=cuenta-gasto-cero,BudgetType=COST,TimeUnit=MONTHLY,BudgetLimit={Amount=1,Unit=USD},CostTypes={IncludeCredit=true}' --notifications-with-subscribers "Notification={NotificationType=ACTUAL,ComparisonOperator=GREATER_THAN,Threshold=0.01,ThresholdType=ABSOLUTE_VALUE},Subscribers=[{SubscriptionType=EMAIL,Address=$email}]"
```

La de 20 USD al mes solo suma los recursos con `project=customer-orders` y no cuenta los créditos: avisa si algo los gasta más rápido de lo previsto. Las comillas simples de `--budget` importan, porque con dobles PowerShell borraría `$customer` del filtro.

```powershell
aws budgets create-budget --account-id $account --budget 'BudgetName=customer-orders-mensual,BudgetType=COST,TimeUnit=MONTHLY,BudgetLimit={Amount=20,Unit=USD},CostTypes={IncludeCredit=false},CostFilters={TagKeyValue=[user:project$customer-orders]}' --notifications-with-subscribers "Notification={NotificationType=ACTUAL,ComparisonOperator=GREATER_THAN,Threshold=100,ThresholdType=PERCENTAGE},Subscribers=[{SubscriptionType=EMAIL,Address=$email}]"
```

Con la CLI, AWS no manda el correo de verificación, y sin verificar no llegan las alertas. En *Budgets*, abre una de las dos alertas y elige *Send Notification* junto a la dirección, que aparece como *Inactive*. El correo llega desde una dirección `@aws.com`; su enlace vale 12 horas y se abre con la sesión de la cuenta iniciada. Con una verificación basta para las dos alertas.

## 3. Los secretos en Parameter Store

CloudFormation no crea parámetros SecureString, así que los dos se cargan con la CLI. La cadena de conexión de Atlas:

```powershell
$uri = [Net.NetworkCredential]::new('', (Read-Host -AsSecureString 'Cadena de Atlas')).Password
```

```powershell
aws ssm put-parameter --region us-east-1 --name /customer-orders/mongodb-uri --type SecureString --value $uri
```

La API key, aleatoria:

```powershell
$bytes = New-Object byte[] 32; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes); $apiKey = -join ($bytes | ForEach-Object { $_.ToString('x2') })
```

```powershell
aws ssm put-parameter --region us-east-1 --name /customer-orders/api-key --type SecureString --value $apiKey
```

Para leerla después, por ejemplo para el mensaje de entrega:

```powershell
aws ssm get-parameter --region us-east-1 --name /customer-orders/api-key --with-decryption --query Parameter.Value --output text
```

## 4. El stack de CDK

`cdk bootstrap` se corre una sola vez y crea el stack `CDKToolkit`:

```powershell
$account = aws sts get-caller-identity --query Account --output text
```

```powershell
cdk bootstrap "aws://$account/us-east-1"
```

Después, desde `infra/`:

```powershell
cd infra
```

```powershell
cdk deploy
```

CDK muestra los cambios de IAM y del grupo de seguridad y pide confirmarlos. El stack se llama `CustomerOrders`, y al terminar muestra cuatro salidas:

| Salida | Qué es |
|---|---|
| `Url` | La URL pública de la app |
| `PublicIp` | La Elastic IP |
| `DeployRoleArn` | El rol de GitHub Actions, que va en el secreto del paso 5 |
| `InstanceId` | La instancia, para entrar con Session Manager |

Opciones de `cdk deploy`:

- Si la cuenta todavía no tiene el proveedor OIDC de GitHub, agrega `-c githubOidcProviderExists=false` y el stack lo crea.
- El rol de GitHub Actions solo acepta los tokens de `main` de este repo. `cdk.json` guarda en `githubSubjectPrefix` el prefijo del `sub` con que GitHub los firma: los repos creados desde el 15 de julio de 2026 usan el formato inmutable, con los IDs de la cuenta y del repo. Desde otro repo, como un fork, cámbialo por el que da `gh api repos/OWNER/REPO/actions/oidc/customization/sub --jq .sub_claim_prefix`.
- Con un dominio propio, agrega `-c domain=pedidos.example.com` y crea un registro A hacia `PublicIp`. Sin él, la URL usa sslip.io: `3.8.1.2` da `3-8-1-2.sslip.io`.
- En Linux o macOS, agrega `--app "../mvnw -q compile exec:java"`; `cdk.json` llama al wrapper de Windows.

`cdk deploy` deja en `infra/` un `cdk.context.json`, con la VPC por omisión y la AMI que encontró. No se sube al repo porque guarda el ID de la cuenta, pero conviene conservarlo: fija la AMI, así que una AMI nueva no reemplaza la instancia.

## 5. El despliegue desde GitHub Actions

El job de despliegue toma el rol del stack con OIDC, sin llaves guardadas. Su ARN va en el secreto `AWS_DEPLOY_ROLE_ARN` del repo:

```powershell
$role = aws cloudformation describe-stacks --region us-east-1 --stack-name CustomerOrders --query "Stacks[0].Outputs[?OutputKey=='DeployRoleArn'].OutputValue" --output text
```

```powershell
gh secret set AWS_DEPLOY_ROLE_ARN --repo Moiches/backend --body $role
```

Desde entonces, cada push a `main` corre el build y las pruebas; si pasan, el job de despliegue:

1. construye la imagen para ARM en un runner ARM de GitHub y la publica en ECR Public;
2. corre el documento de Run Command `customer-orders-deploy` en la instancia: escribe Compose, Caddy y el script de despliegue, lee los secretos de Parameter Store y levanta la versión nueva;
3. espera a que la app esté lista y prueba la URL pública por HTTPS: `/actuator/health` responde y `/api/v1/customers` sin API key da 401.

Sin el secreto, el despliegue se salta con un aviso. Para desplegar sin un commit nuevo:

```powershell
gh workflow run CI --repo Moiches/backend --ref main
```

Después de `cdk deploy`, espera unos minutos antes del primer despliegue: la instancia instala Docker al arrancar y tiene que registrarse en Systems Manager.

## 6. Comprobar el despliegue

```powershell
$url = aws cloudformation describe-stacks --region us-east-1 --stack-name CustomerOrders --query "Stacks[0].Outputs[?OutputKey=='Url'].OutputValue" --output text
```

```powershell
Invoke-RestMethod "$url/actuator/health"
```

Con la API key del paso 3:

```powershell
Invoke-RestMethod "$url/api/v1/customers" -Headers @{ 'X-API-Key' = $apiKey }
```

Para ver los logs, entra a la instancia desde la consola: EC2, la instancia, *Connect* y *Session Manager*. La sincronización deja una línea cada 5 minutos:

```bash
sudo docker compose -f /opt/customer-orders/compose.yaml logs app | grep "Pedidos sincronizados"
```

## Operación

- **Cambiar un secreto:** el mismo `put-parameter` con `--overwrite`, y otro despliegue. La instancia lee los secretos en cada despliegue.
- **Volver a una versión anterior:** se corre el documento con el tag de un commit anterior; las imágenes se etiquetan con el SHA completo del commit.

```powershell
aws ssm send-command --region us-east-1 --document-name customer-orders-deploy --document-version '$LATEST' --instance-ids <InstanceId> --parameters "image=public.ecr.aws/<alias>/customer-orders:<sha>"
```

- **Cambios en `infra/`:** el workflow Infra prueba el stack y los archivos de la instancia en cada PR, pero no despliega. Se aplican con `cdk deploy`. Un cambio en `compose.yaml`, el `Caddyfile` o `deploy.sh` llega a la instancia en el siguiente despliegue. Un cambio en `bootstrap.sh` reemplaza la instancia, y la nueva queda vacía hasta que corre `gh workflow run`.
- **Si un despliegue falla:** el log del job muestra la salida del documento, pero no los logs de la app, porque el repo es público. Esos se ven en la instancia, con Session Manager. Si falla al tomar el rol, con `Not authorized to perform sts:AssumeRoleWithWebIdentity`, el `githubSubjectPrefix` de `cdk.json` no coincide con el del repo.

## Al terminar la evaluación

En este orden:

1. Borra el repositorio de ECR Public con sus imágenes. CloudFormation no borra un repositorio que tiene imágenes:

```powershell
aws ecr-public delete-repository --region us-east-1 --repository-name customer-orders --force
```

2. Borra el stack desde `infra/`. Se van la instancia, su disco, la Elastic IP, los roles, el documento y los parámetros que publica el stack:

```powershell
cdk destroy
```

3. Borra los dos secretos:

```powershell
aws ssm delete-parameters --region us-east-1 --names /customer-orders/mongodb-uri /customer-orders/api-key
```

4. Borra el stack `CDKToolkit`. Si la cuenta tiene otros stacks de bootstrap con otro calificador, son de otros proyectos y se quedan:

```powershell
aws cloudformation delete-stack --region us-east-1 --stack-name CDKToolkit
```

5. Su bucket, `cdk-hnb659fds-assets-<cuenta>-us-east-1`, sobrevive al stack: vacíalo desde la consola de S3 con *Empty*, que también borra las versiones, y bórralo.
6. Borra el secreto del repo con `gh secret delete AWS_DEPLOY_ROLE_ARN --repo Moiches/backend` y, en Atlas, el usuario de solo lectura.
7. Deja las alertas de Budgets hasta que la factura ya no muestre cargos nuevos.
