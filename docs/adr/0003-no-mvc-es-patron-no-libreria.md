# "No MVC" se refiere al patrón de arquitectura, no a la librería spring-webmvc

El examen prohíbe el patrón MVC. Lo interpretamos como la prohibición de organizar el código en capas modelo-vista-controlador, no como la prohibición de la pila servlet de Spring. Usamos Spring Web sobre servlets con hilos virtuales; los controladores REST existen solo como adaptadores de entrada que traducen HTTP a casos de uso y no contienen lógica de negocio.

## Opciones consideradas

- WebFlux reactivo: la concurrencia de I/O que lo justificaba ya la dan los hilos virtuales, sin llevar programación reactiva al dominio ni a las pruebas.
- Endpoints funcionales (`RouterFunction`): evitan la palabra "controller", pero no cambian la arquitectura.
