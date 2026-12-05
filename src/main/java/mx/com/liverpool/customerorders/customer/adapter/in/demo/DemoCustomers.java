package mx.com.liverpool.customerorders.customer.adapter.in.demo;

import java.util.List;
import mx.com.liverpool.customerorders.customer.application.port.in.CustomerData;
import mx.com.liverpool.customerorders.customer.application.port.in.ShippingAddressData;
import mx.com.liverpool.customerorders.customer.domain.Email;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;

/**
 * Los clientes ficticios de la demo, con correos {@code @example.com}: uno por cada {@code
 * userId} real del sistema de pedidos y uno sin pedidos.
 *
 * <p>Falta María ({@code 75c97531-abf5-4524-8107-90aa48d08efc}) a propósito: el ejemplo de
 * {@code POST /api/v1/customers} del contrato y {@code demo.http} la dan de alta en vivo, para
 * mostrar que nace con sus 3 pedidos.
 */
public final class DemoCustomers {

  private DemoCustomers() {}

  /**
   * Lista los clientes de la demo, ordenados por identificador.
   *
   * @return los 6 clientes
   */
  public static List<DemoCustomer> all() {
    return List.of(jorge(), ana(), sofia(), luis(), valeria(), ricardo());
  }

  /** Su identificador no es UUID. Tiene un pedido en Monterrey Centro y dos direcciones. */
  private static DemoCustomer jorge() {
    return new DemoCustomer(
        new CustomerId("12665a1b2c3d4e5f6a7b8c9d0e"),
        new CustomerData("Jorge", "Ramírez", null, new Email("jorge.ramirez@example.com")),
        List.of(
            new ShippingAddressData(
                "Avenida Constitución",
                "2050",
                null,
                "Centro",
                "64000",
                "Monterrey",
                "Monterrey",
                "Nuevo León",
                "Portón café junto a la farmacia",
                true),
            new ShippingAddressData(
                "Calle Padre Mier",
                "1100",
                "4",
                "Centro",
                "64000",
                "Monterrey",
                "Monterrey",
                "Nuevo León",
                null,
                false)));
  }

  /** Tiene un pedido en Angelópolis; su número difiere en un dígito del de Luis. */
  private static DemoCustomer ana() {
    return new DemoCustomer(
        new CustomerId("93a5c099-3bbe-4718-8a0a-2e1bae0e08c8"),
        new CustomerData("Ana", "Gutiérrez", "Mora", new Email("ana.gutierrez@example.com")),
        List.of(
            new ShippingAddressData(
                "Boulevard Atlixcáyotl",
                "5208",
                "B-12",
                "Reserva Territorial Atlixcáyotl",
                "72197",
                "San Andrés Cholula",
                "San Andrés Cholula",
                "Puebla",
                "Torre de departamentos junto a la plaza",
                true)));
  }

  /** Tiene un pedido en Galerías Toluca. */
  private static DemoCustomer sofia() {
    return new DemoCustomer(
        new CustomerId("aa2ae8bf-6b32-45dc-bb69-14e899bd8fed"),
        new CustomerData("Sofía", "Martínez", "Ortega", new Email("sofia.martinez@example.com")),
        List.of(
            new ShippingAddressData(
                "Paseo Tollocan",
                "1200",
                null,
                "Universidad",
                "50130",
                "Toluca",
                "Toluca de Lerdo",
                "Estado de México",
                "Edificio gris frente al parque",
                true)));
  }

  /** Tiene un pedido en Galerías Serdán; su número difiere en un dígito del de Ana. */
  private static DemoCustomer luis() {
    return new DemoCustomer(
        new CustomerId("b446eb39-84fc-46e2-923b-91771d806c38"),
        new CustomerData("Luis", "Castillo", "Reyes", new Email("luis.castillo@example.com")),
        List.of(
            new ShippingAddressData(
                "Calle 5 de Mayo",
                "410",
                "2",
                "Centro",
                "72000",
                "Puebla",
                "Puebla",
                "Puebla",
                null,
                true)));
  }

  /** No tiene pedidos en el sistema de pedidos. */
  private static DemoCustomer valeria() {
    return new DemoCustomer(
        new CustomerId("e3b8a7d2-5c41-4f9e-8a6b-2d7c9f1e0a53"),
        new CustomerData("Valeria", "Núñez", "Ibarra", new Email("valeria.nunez@example.com")),
        List.of(
            new ShippingAddressData(
                "Avenida Insurgentes Sur",
                "1605",
                "801",
                "San José Insurgentes",
                "03900",
                "Benito Juárez",
                "Ciudad de México",
                "Ciudad de México",
                null,
                true)));
  }

  /** Tiene un pedido en Parque Puebla. No tiene apellido materno ni direcciones de envío. */
  private static DemoCustomer ricardo() {
    return new DemoCustomer(
        new CustomerId("f6ec8262-7017-4532-a382-70c86e7844fc"),
        new CustomerData("Ricardo", "Flores", null, new Email("ricardo.flores@example.com")),
        List.of());
  }
}
