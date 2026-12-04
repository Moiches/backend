# Monolito modular hexagonal con límites verificados por ArchUnit

El servicio es un solo deployable con tres módulos (Clientes, Pedidos y Búsqueda), cada uno con dominio, casos de uso, puertos y adaptadores. El dominio y los casos de uso no dependen de Spring: el cableado vive en clases de configuración de infraestructura, y pruebas de ArchUnit en CI fallan si una dependencia apunta del núcleo hacia los adaptadores o si un módulo usa el interior de otro. Así, la ausencia del patrón MVC que exige el examen queda demostrada por una prueba y no solo afirmada.

## Opciones consideradas

- Hexagonal plano: sin fronteras entre módulos, los contextos se mezclan con el tiempo.
- Spring Modulith: su verificación se encima con la de ArchUnit y agrega anotaciones de Spring en los paquetes del núcleo.
- Maven multimódulo, con el dominio en un módulo sin Spring: el compilador daría la garantía, pero complica el build para quien evalúa; ArchUnit da la misma garantía en un solo módulo.

## Consecuencias

- Hay código de mapeo entre objetos de dominio y documentos de MongoDB; es el costo aceptado a cambio de un núcleo independiente del framework.
- Separar un módulo en su propio servicio no requiere reescribir su dominio.
