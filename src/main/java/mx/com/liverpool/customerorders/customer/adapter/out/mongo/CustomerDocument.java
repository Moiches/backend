package mx.com.liverpool.customerorders.customer.adapter.out.mongo;

import java.util.ArrayList;
import java.util.List;
import mx.com.liverpool.customerorders.customer.domain.Customer;
import mx.com.liverpool.customerorders.customer.domain.Email;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.OrderNumber;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Un cliente en la colección {@code customers}, con sus direcciones de envío embebidas.
 *
 * <p>El {@code _id} es el identificador del cliente. {@code emailKey} guarda el correo en
 * minúsculas para el índice único, y {@code version} permite detectar cambios simultáneos.
 */
@Document(CustomerDocument.COLLECTION)
class CustomerDocument {

  static final String COLLECTION = "customers";
  static final String EMAIL_KEY = "emailKey";
  static final String ORDERS = "orders";
  static final String VERSION = "version";

  @Id String id;
  String firstName;
  String paternalLastName;
  String maternalLastName;
  String email;
  String emailKey;
  List<ShippingAddressDocument> addresses = new ArrayList<>();
  List<String> orders = new ArrayList<>();
  @Version Long version;

  static CustomerDocument from(Customer customer) {
    CustomerDocument document = new CustomerDocument();
    document.id = customer.id().value();
    document.firstName = customer.firstName();
    document.paternalLastName = customer.paternalLastName();
    document.maternalLastName = customer.maternalLastName();
    document.email = customer.email().value();
    document.emailKey = customer.email().key();
    document.addresses =
        customer.shippingAddresses().stream().map(ShippingAddressDocument::from).toList();
    document.orders = customer.orders().stream().map(OrderNumber::value).toList();
    document.version = customer.version();
    return document;
  }

  Customer toCustomer() {
    return Customer.restore(
        new CustomerId(id),
        firstName,
        paternalLastName,
        maternalLastName,
        new Email(email),
        addresses.stream().map(ShippingAddressDocument::toShippingAddress).toList(),
        orders.stream().map(OrderNumber::new).toList(),
        version);
  }
}
