# Arquitectura

El servicio es un monolito modular hexagonal ([ADR-0002](adr/0002-monolito-modular-hexagonal.md)): un solo despliegue con tres módulos, Clientes, Pedidos y Búsqueda, y un módulo compartido. Los diagramas siguen los niveles del modelo C4, del contexto a los componentes, y terminan con el despliegue en AWS y las secuencias de sincronización y de búsqueda. Los términos son los del [glosario](../GLOSSARY.md).

## Contexto

```mermaid
flowchart LR
    usuarios(["Equipo de ventas y sistemas internos<br/>[Persona]"])
    servicio["Servicio de gestión de pedidos<br/>[Sistema]<br/>Clientes, direcciones de envío, pedidos y búsqueda flexible"]
    sistema["Sistema de pedidos<br/>[Sistema externo: mockapi]<br/>Dueño de los pedidos y sus artículos"]
    usuarios -->|"Usa el API por HTTPS con X-API-Key"| servicio
    servicio -->|"Copia los pedidos al arrancar y cada 5 minutos"| sistema
```

Los pedidos son del sistema de pedidos. El servicio no los cambia: guarda una copia local para consultarlos y buscarlos aunque ese sistema falle o responda lento ([ADR-0001](adr/0001-pedidos-desde-copia-local.md)).

## Contenedores

```mermaid
flowchart LR
    usuarios(["Equipo de ventas y sistemas internos<br/>[Persona]"])
    sistema["Sistema de pedidos<br/>[Sistema externo: mockapi]"]
    subgraph servicio ["Servicio de gestión de pedidos"]
        caddy["Caddy<br/>[Proxy inverso]<br/>HTTPS con certificado de Let's Encrypt"]
        api["API<br/>[Java 21 y Spring Boot 3.5]<br/>Módulos Clientes, Pedidos y Búsqueda"]
        base[("Base de datos<br/>[MongoDB con MongoDB Search]<br/>Clientes, copia local y proyección de búsqueda")]
    end
    usuarios -->|"HTTPS y JSON"| caddy
    caddy -->|"HTTP dentro de la instancia"| api
    api -->|"Lee, escribe y busca con $search"| base
    api -->|"GET /pedidos y /items por páginas"| sistema
```

- **Caddy** solo está en la nube. En local, el API escucha directo en `localhost:8080`.
- **La base** es Atlas Free en la nube y `mongodb-atlas-local` en local; las dos traen MongoDB Search. Cada módulo es dueño de sus colecciones ([plan, §4](plan.md#datos)).

## Componentes

Dentro del API, cada módulo es un hexágono. Los adaptadores de entrada llaman a los casos de uso por sus puertos de entrada, y los casos de uso salen al exterior solo por sus puertos de salida, que implementan los adaptadores de salida. Las flechas llevan el nombre de los puertos. Las punteadas van de los oyentes de Clientes y Búsqueda al servicio que publica `OrdersSynchronized`.

```mermaid
flowchart TB
    subgraph clientes ["Clientes"]
        cIn["CustomerController<br/>ShippingAddressController<br/>OrdersSynchronizedListener<br/>DemoCustomerSeeder"]
        cApp["CustomerService"]
        cOut["MongoCustomerRepository"]
    end
    subgraph pedidos ["Pedidos"]
        oIn["OrderController<br/>SyncController<br/>ScheduledOrderSync<br/>OrderSyncHealthIndicator"]
        oApp["OrderSynchronizationService<br/>OrderQueryService"]
        oOut["MockApiOrderSystem<br/>o JsonCopyOrderSystem<br/>MongoOrderRepository<br/>MongoSyncRunRepository<br/>ShedLockSyncLock<br/>SpringOrderEvents<br/>MicrometerSyncMonitor"]
    end
    subgraph busqueda ["Búsqueda"]
        sIn["SearchController<br/>ProjectionRebuildListener"]
        sApp["SearchService"]
        sOut["MongoSearchProjection<br/>SearchIndexes<br/>MicrometerSearchMonitor"]
    end
    sistema["Sistema de pedidos"]
    base[("MongoDB")]

    cIn -->|"ManageCustomers<br/>ManageShippingAddresses<br/>ListCustomerOrders<br/>RefreshCustomerOrders"| cApp
    cIn -.->|"Escucha<br/>OrdersSynchronized"| oApp
    cApp -->|"CustomerRepository"| cOut
    cApp -->|"QueryOrders"| oApp
    oIn -->|"SynchronizeOrders<br/>QueryOrders<br/>QuerySyncStatus"| oApp
    oApp -->|"OrderSystem, OrderRepository<br/>SyncRunRepository, SyncLock<br/>OrderEvents, SyncMonitor"| oOut
    sIn -->|"SearchOrders<br/>SearchItems<br/>RebuildSearchProjection"| sApp
    sIn -.->|"Escucha<br/>OrdersSynchronized"| oApp
    sApp -->|"QueryOrders"| oApp
    sApp -->|"SearchProjection<br/>SearchMonitor"| sOut
    oOut --> sistema
    cOut --> base
    oOut --> base
    sOut --> base
```

ArchUnit verifica estas reglas en cada build:

- `domain` y `application` no dependen de Spring ni de los adaptadores.
- Un módulo solo usa de otro sus puertos de entrada y sus eventos: Clientes y Búsqueda leen los pedidos con `QueryOrders` y reaccionan a `OrdersSynchronized`.
- Los adaptadores web solo llaman a puertos de entrada, y son los únicos que usan las interfaces generadas del contrato.
- No hay ciclos entre módulos.

El módulo compartido (`shared`) trae los valores que cruzan módulos, como `CustomerId`, `OrderNumber` y `SalesChannel`, la API key y los errores en Problem Details.

## Despliegue en AWS

```mermaid
flowchart LR
    admin(["Quien administra la cuenta"])
    github["GitHub Actions"]
    usuarios(["Quien usa el API"])
    subgraph aws ["AWS, us-east-1"]
        ecr["ECR Public<br/>Imagen arm64 de la app"]
        ssm["Systems Manager<br/>Run Command y Parameter Store"]
        subgraph ec2 ["EC2 t4g.small con Elastic IP"]
            caddy["Caddy"]
            api["API"]
        end
    end
    atlas[("MongoDB Atlas Free")]
    admin -->|"cdk deploy desde infra/"| aws
    github -->|"Toma el rol con OIDC y publica la imagen"| ecr
    github -->|"Corre el documento de despliegue"| ssm
    ssm -->|"Escribe Compose y Caddy, y corre deploy.sh"| ec2
    ec2 -->|"Lee MONGODB_URI y la API key"| ssm
    ec2 -->|"Descarga la imagen"| ecr
    usuarios -->|"HTTPS"| caddy
    caddy --> api
    api --> atlas
```

- `cdk deploy` crea la infraestructura una vez, y cada merge a `main` publica la imagen y la despliega ([ADR-0015](adr/0015-ec2-con-docker-y-atlas-free.md), [ADR-0016](adr/0016-infraestructura-con-cdk-en-java.md)).
- La instancia solo abre los puertos 80 y 443; se entra con Session Manager, sin SSH.
- GitHub Actions no guarda llaves: toma un rol que solo acepta los workflows de `main` de este repo.
- La [guía de despliegue](despliegue.md) tiene el paso a paso, la operación y el borrado.

## Sincronización

```mermaid
sequenceDiagram
    autonumber
    participant D as Disparador
    participant S as OrderSynchronizationService
    participant L as ShedLock
    participant O as Sistema de pedidos
    participant R as Copia local
    participant C as Clientes
    participant B as Búsqueda
    D->>S: sincronizar
    S->>L: tomar el candado
    alt otra sincronización tiene el candado
        S-->>D: SyncInProgressException, 409 en POST /api/v1/sync
    else candado tomado
        S->>O: GET /pedidos y /items por páginas
        alt el sistema de pedidos no responde
            O-->>S: falla tras los reintentos o con el circuito abierto
            S->>S: registra la falla y la copia no cambia
            S-->>D: OrderSystemUnavailableException, 502 en POST /api/v1/sync
        else descarga completa
            O-->>S: pedidos traducidos por la capa anticorrupción
            S->>R: upsert de lo que llegó y borrado de lo que ya no existe
            S->>S: guarda la corrida en sync_runs y la registra en métricas y log
            S->>C: OrdersSynchronized
            C->>C: recalcula orders de cada cliente
            S->>B: OrdersSynchronized
            B->>B: reconstruye search_orders y search_items
            S-->>D: lo que cambió en la copia
        end
    end
```

- **Disparadores:** al arrancar, cada 5 minutos y con `POST /api/v1/sync`.
- **Descarga:** timeouts de 2 s para conectar y 5 s para leer, 3 reintentos con backoff y circuit breaker de Resilience4j.
- **Oyentes:** corren en el mismo hilo, así que al terminar la sincronización `orders` y la proyección de búsqueda ya están al día. Si uno falla, se registra y la siguiente sincronización lo repite.
- **Datos sucios:** la capa anticorrupción los limpia o los omite, y cuenta cada caso por motivo ([plan, §4](plan.md#sincronización)).

## Búsqueda

```mermaid
sequenceDiagram
    autonumber
    actor U as Quien busca
    participant W as SearchController
    participant S as SearchService
    participant P as MongoSearchProjection
    participant M as MongoDB Search
    U->>W: GET /api/v1/orders/search?storeName=monterey
    W->>W: arma la búsqueda y el dominio normaliza el texto
    W->>S: searchOrders
    S->>P: findOrders, medido con la métrica search.queries
    P->>M: $search sobre el índice orders_search
    Note over P,M: Cada parámetro suma 100 si coincide exacto, 10 por prefijo y 1 si es aproximado
    M-->>P: pedidos por puntaje y luego por número de pedido
    P-->>S: pedidos
    S-->>W: pedidos
    W-->>U: 200 con 301009163489 y 632005897
```

- **Normalización:** vive en el dominio y se aplica igual a los datos y a la consulta: minúsculas, sin acentos ni signos y un espacio entre palabras ([ADR-0010](adr/0010-normalizacion-del-texto-en-el-dominio.md)).
- **Tolerancia a errores:** solo en la tienda y el nombre del artículo, con un error y la primera letra fija ([ADR-0011](adr/0011-tolerancia-a-errores-solo-en-texto-libre.md)). Aquí, `monterey` encuentra «Monterrey Centro».
- **Proyección:** Búsqueda la reconstruye tras cada sincronización con los pedidos que le da Pedidos ([ADR-0014](adr/0014-busqueda-con-proyeccion-propia.md)). Los casos de la [sección 6 del plan](plan.md#6-búsqueda-flexible) muestran qué encuentra cada búsqueda.
