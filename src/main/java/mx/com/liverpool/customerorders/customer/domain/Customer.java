package mx.com.liverpool.customerorders.customer.domain;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import mx.com.liverpool.customerorders.shared.domain.Texts;

/**
 * Cliente: persona que hace pedidos en Liverpool. Es la raíz del agregado que incluye sus
 * direcciones de envío y los números de sus pedidos.
 *
 * <p>Reglas que protege:
 *
 * <ul>
 *   <li>Tiene hasta {@value #MAX_SHIPPING_ADDRESSES} direcciones de envío, en el orden en que se
 *       agregaron.
 *   <li>Si tiene direcciones, exactamente una es la predeterminada. La primera que se agrega lo
 *       es; {@code isDefault} en {@code true} vuelve predeterminada a otra, y si se borra la
 *       predeterminada, su lugar lo toma la más antigua de las restantes.
 * </ul>
 *
 * <p>Los nombres y los textos de las direcciones se guardan sin espacios en los extremos. La
 * versión cuenta los cambios guardados: la asigna el repositorio y sirve para detectar cambios
 * simultáneos.
 */
public final class Customer {

  /** Máximo de direcciones de envío por cliente. */
  public static final int MAX_SHIPPING_ADDRESSES = 10;

  /** Versión de un cliente que todavía no se guarda. */
  public static final long INITIAL_VERSION = 0;

  private static final int MAX_NAME_LENGTH = 100;

  private final CustomerId id;
  private final List<ShippingAddress> shippingAddresses;
  private final long version;
  private List<OrderNumber> orders;
  private String firstName;
  private String paternalLastName;
  private String maternalLastName;
  private Email email;

  private Customer(
      CustomerId id,
      List<ShippingAddress> shippingAddresses,
      List<OrderNumber> orders,
      long version) {
    this.id = Objects.requireNonNull(id, "id");
    this.shippingAddresses = new ArrayList<>(shippingAddresses);
    this.orders = List.copyOf(orders);
    if (version < 0) {
      throw new IllegalArgumentException("La versión de un cliente no puede ser negativa.");
    }
    this.version = version;
    checkShippingAddresses(this.shippingAddresses);
  }

  /**
   * Da de alta a un cliente nuevo, sin direcciones de envío ni pedidos. Sus pedidos se asignan
   * con {@link #replaceOrders(List)}.
   *
   * @param id identificador del cliente en el sistema de pedidos
   * @param firstName nombre o nombres
   * @param paternalLastName apellido paterno
   * @param maternalLastName apellido materno, o {@code null} si no tiene
   * @param email correo electrónico
   * @return el cliente, con la versión {@value #INITIAL_VERSION}
   * @throws mx.com.liverpool.customerorders.shared.domain.InvalidValueException si algún dato
   *     no cumple sus reglas
   */
  public static Customer register(
      CustomerId id,
      String firstName,
      String paternalLastName,
      String maternalLastName,
      Email email) {
    Customer customer = new Customer(id, List.of(), List.of(), INITIAL_VERSION);
    customer.changeData(firstName, paternalLastName, maternalLastName, email);
    return customer;
  }

  /**
   * Reconstruye a un cliente que ya estaba guardado.
   *
   * @param id identificador del cliente en el sistema de pedidos
   * @param firstName nombre o nombres
   * @param paternalLastName apellido paterno
   * @param maternalLastName apellido materno, o {@code null} si no tiene
   * @param email correo electrónico
   * @param shippingAddresses direcciones de envío, en el orden en que se agregaron
   * @param orders números de sus pedidos
   * @param version versión guardada
   * @return el cliente
   * @throws IllegalArgumentException si las direcciones no cumplen las reglas del agregado
   */
  public static Customer restore(
      CustomerId id,
      String firstName,
      String paternalLastName,
      String maternalLastName,
      Email email,
      List<ShippingAddress> shippingAddresses,
      List<OrderNumber> orders,
      long version) {
    Customer customer = new Customer(id, shippingAddresses, orders, version);
    customer.changeData(firstName, paternalLastName, maternalLastName, email);
    return customer;
  }

  /**
   * Reemplaza el nombre, los apellidos y el correo. Si un dato no es válido, no cambia nada.
   *
   * @param firstName nombre o nombres
   * @param paternalLastName apellido paterno
   * @param maternalLastName apellido materno, o {@code null} si no tiene
   * @param email correo electrónico
   * @throws mx.com.liverpool.customerorders.shared.domain.InvalidValueException si algún dato
   *     no cumple sus reglas
   */
  public void changeData(
      String firstName, String paternalLastName, String maternalLastName, Email email) {
    Objects.requireNonNull(email, "email");
    String checkedFirstName = Texts.required("firstName", firstName, MAX_NAME_LENGTH);
    String checkedPaternalLastName =
        Texts.required("paternalLastName", paternalLastName, MAX_NAME_LENGTH);
    String checkedMaternalLastName =
        Texts.optional("maternalLastName", maternalLastName, MAX_NAME_LENGTH);
    this.firstName = checkedFirstName;
    this.paternalLastName = checkedPaternalLastName;
    this.maternalLastName = checkedMaternalLastName;
    this.email = email;
  }

  /**
   * Reemplaza los números de pedido del cliente por los que tiene en la copia local de pedidos.
   *
   * @param orders los números de sus pedidos, ordenados como texto
   */
  public void replaceOrders(List<OrderNumber> orders) {
    this.orders = List.copyOf(orders);
  }

  /**
   * Agrega una dirección de envío al final de la lista.
   *
   * <p>La primera dirección queda como predeterminada. Las siguientes, solo si llegan con
   * {@code isDefault} en {@code true}, y entonces la anterior deja de serlo.
   *
   * @param address la dirección, con un identificador que el cliente aún no tiene
   * @return la dirección como quedó, con su marca de predeterminada definitiva
   * @throws AddressLimitReachedException si el cliente ya tiene {@value #MAX_SHIPPING_ADDRESSES}
   *     direcciones
   */
  public ShippingAddress addShippingAddress(ShippingAddress address) {
    Objects.requireNonNull(address, "address");
    if (shippingAddresses.size() >= MAX_SHIPPING_ADDRESSES) {
      throw new AddressLimitReachedException(id);
    }
    if (indexOf(address.addressId()) >= 0) {
      throw new IllegalArgumentException(
          "El cliente ya tiene la dirección de envío " + address.addressId() + ".");
    }
    boolean makeDefault = shippingAddresses.isEmpty() || address.isDefault();
    if (makeDefault) {
      clearDefault();
    }
    ShippingAddress added = address.withDefault(makeDefault);
    shippingAddresses.add(added);
    return added;
  }

  /**
   * Reemplaza los datos de una dirección de envío y conserva su lugar en la lista.
   *
   * <p>{@code isDefault} en {@code true} la vuelve la predeterminada. En {@code false} no le
   * quita la marca, porque siempre debe haber una: para cambiarla, se marca otra con
   * {@code true}.
   *
   * @param address los datos nuevos, con el identificador de la dirección que se cambia
   * @return la dirección como quedó, con su marca de predeterminada definitiva
   * @throws ShippingAddressNotFoundException si el cliente no tiene esa dirección
   */
  public ShippingAddress replaceShippingAddress(ShippingAddress address) {
    int index = requireIndexOf(address.addressId());
    boolean makeDefault = address.isDefault() || shippingAddresses.get(index).isDefault();
    if (address.isDefault()) {
      clearDefault();
    }
    ShippingAddress replaced = address.withDefault(makeDefault);
    shippingAddresses.set(index, replaced);
    return replaced;
  }

  /**
   * Borra una dirección de envío. Si era la predeterminada, la más antigua de las restantes
   * toma su lugar.
   *
   * @param addressId identificador de la dirección
   * @throws ShippingAddressNotFoundException si el cliente no tiene esa dirección
   */
  public void removeShippingAddress(UUID addressId) {
    ShippingAddress removed = shippingAddresses.remove(requireIndexOf(addressId));
    if (removed.isDefault() && !shippingAddresses.isEmpty()) {
      shippingAddresses.set(0, shippingAddresses.get(0).withDefault(true));
    }
  }

  /**
   * Busca una dirección de envío del cliente.
   *
   * @param addressId identificador de la dirección
   * @return la dirección
   * @throws ShippingAddressNotFoundException si el cliente no tiene esa dirección
   */
  public ShippingAddress shippingAddress(UUID addressId) {
    return shippingAddresses.get(requireIndexOf(addressId));
  }

  /**
   * Devuelve las direcciones de envío en el orden en que se agregaron.
   *
   * @return una copia de solo lectura de las direcciones
   */
  public List<ShippingAddress> shippingAddresses() {
    return List.copyOf(shippingAddresses);
  }

  /**
   * Devuelve el identificador del cliente.
   *
   * @return el identificador en el sistema de pedidos
   */
  public CustomerId id() {
    return id;
  }

  /**
   * Devuelve el nombre o los nombres del cliente.
   *
   * @return el nombre
   */
  public String firstName() {
    return firstName;
  }

  /**
   * Devuelve el apellido paterno.
   *
   * @return el apellido paterno
   */
  public String paternalLastName() {
    return paternalLastName;
  }

  /**
   * Devuelve el apellido materno.
   *
   * @return el apellido materno, o {@code null} si no tiene
   */
  public String maternalLastName() {
    return maternalLastName;
  }

  /**
   * Devuelve el correo electrónico.
   *
   * @return el correo
   */
  public Email email() {
    return email;
  }

  /**
   * Devuelve los números de pedido del cliente según la última sincronización.
   *
   * @return una lista de solo lectura
   */
  public List<OrderNumber> orders() {
    return orders;
  }

  /**
   * Devuelve la versión guardada del cliente.
   *
   * @return la versión; {@value #INITIAL_VERSION} si todavía no se guarda
   */
  public long version() {
    return version;
  }

  private int indexOf(UUID addressId) {
    for (int i = 0; i < shippingAddresses.size(); i++) {
      if (shippingAddresses.get(i).addressId().equals(addressId)) {
        return i;
      }
    }
    return -1;
  }

  private int requireIndexOf(UUID addressId) {
    int index = indexOf(addressId);
    if (index < 0) {
      throw new ShippingAddressNotFoundException(id, addressId);
    }
    return index;
  }

  private void clearDefault() {
    shippingAddresses.replaceAll(address -> address.withDefault(false));
  }

  private static void checkShippingAddresses(List<ShippingAddress> addresses) {
    if (addresses.size() > MAX_SHIPPING_ADDRESSES) {
      throw new IllegalArgumentException(
          "Un cliente tiene como máximo " + MAX_SHIPPING_ADDRESSES + " direcciones de envío.");
    }
    Set<UUID> ids = new HashSet<>();
    int defaults = 0;
    for (ShippingAddress address : addresses) {
      if (!ids.add(address.addressId())) {
        throw new IllegalArgumentException(
            "Un cliente no repite el identificador de sus direcciones de envío.");
      }
      if (address.isDefault()) {
        defaults++;
      }
    }
    if (!addresses.isEmpty() && defaults != 1) {
      throw new IllegalArgumentException(
          "Un cliente con direcciones de envío tiene exactamente una predeterminada.");
    }
  }
}
