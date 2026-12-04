package mx.com.liverpool.customerorders;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Punto de entrada del servicio de gestión de pedidos.
 *
 * <p>Arranca el monolito modular con sus tres módulos (Clientes, Pedidos y Búsqueda) y el código
 * compartido. Cada módulo registra sus beans desde su propio paquete {@code config}.
 */
@SpringBootApplication
public class CustomerOrdersApplication {

  /**
   * Arranca la aplicación.
   *
   * @param args argumentos de la línea de comandos, que Spring Boot interpreta como propiedades
   */
  public static void main(String[] args) {
    SpringApplication.run(CustomerOrdersApplication.class, args);
  }
}
