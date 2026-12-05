package mx.com.liverpool.customerorders.order.adapter.out.mongo;

import static mx.com.liverpool.customerorders.order.OrderFixtures.MARIA;
import static mx.com.liverpool.customerorders.order.OrderFixtures.PHYSICAL_STORE;
import static mx.com.liverpool.customerorders.order.OrderFixtures.SINGLE_ITEM;
import static mx.com.liverpool.customerorders.order.OrderFixtures.TOLUCA_CUSTOMER;
import static mx.com.liverpool.customerorders.order.OrderFixtures.WITHOUT_DETAIL;
import static mx.com.liverpool.customerorders.order.OrderFixtures.WITH_DETAIL;
import static mx.com.liverpool.customerorders.order.OrderFixtures.physicalStore;
import static mx.com.liverpool.customerorders.order.OrderFixtures.singleItem;
import static mx.com.liverpool.customerorders.order.OrderFixtures.withDetail;
import static mx.com.liverpool.customerorders.order.OrderFixtures.withoutDetail;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import mx.com.liverpool.customerorders.RunningApplication;
import mx.com.liverpool.customerorders.order.application.port.out.OrderChanges;
import mx.com.liverpool.customerorders.order.domain.Order;
import mx.com.liverpool.customerorders.order.domain.Store;
import mx.com.liverpool.customerorders.shared.domain.CustomerId;
import mx.com.liverpool.customerorders.shared.domain.Page;
import mx.com.liverpool.customerorders.shared.domain.PageRequest;
import mx.com.liverpool.customerorders.shared.domain.SalesChannel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexField;
import org.springframework.data.mongodb.core.query.Query;

/**
 * El repositorio de pedidos contra MongoDB real: reemplazo de la copia local, búsquedas por número
 * y por cliente, y el índice por cliente que crea la aplicación al arrancar.
 */
@RunningApplication
class MongoOrderRepositoryIT {

  @Autowired
  private MongoOrderRepository repository;

  @Autowired
  private MongoTemplate mongoTemplate;

  @BeforeEach
  void startWithoutOrders() {
    mongoTemplate.remove(new Query(), OrderDocument.class);
  }

  @Test
  void theApplicationCreatesTheCustomerIndexAtStartup() {
    assertThat(mongoTemplate.indexOps(OrderDocument.class).getIndexInfo())
        .filteredOn(index -> index.getName().equals(MongoOrderRepository.CUSTOMER_INDEX))
        .singleElement()
        .satisfies(
            index ->
                assertThat(index.getIndexFields())
                    .extracting(IndexField::getKey)
                    .containsExactly(OrderDocument.USER_ID, "_id"));
  }

  @Test
  void keepsEveryFieldOfTheOrders() {
    List<Order> orders = List.of(withDetail(), withoutDetail(), singleItem(), physicalStore());

    repository.replaceAll(orders);

    assertThat(orders)
        .allSatisfy(order -> assertThat(repository.findByNumber(order.number())).contains(order));
  }

  @Test
  void keepsOrdersWithoutEstimatedDeliveryDate() {
    Order undated =
        new Order(
            SINGLE_ITEM,
            MARIA,
            SalesChannel.ONLINE,
            Optional.empty(),
            new Store("Monterrey Centro"),
            singleItem().items());

    repository.replaceAll(List.of(undated));

    assertThat(repository.findByNumber(SINGLE_ITEM)).contains(undated);
  }

  @Test
  void countsWhatEachReplacementInsertsUpdatesAndDeletes() {
    OrderChanges first =
        repository.replaceAll(List.of(withDetail(), withoutDetail(), singleItem()));
    Order moved =
        new Order(
            SINGLE_ITEM,
            MARIA,
            SalesChannel.ONLINE,
            singleItem().estimatedDeliveryDate(),
            new Store("Liverpool Insurgentes"),
            singleItem().items());

    OrderChanges second = repository.replaceAll(List.of(withDetail(), moved, physicalStore()));

    assertThat(first).isEqualTo(new OrderChanges(3, 0, 0));
    assertThat(second).isEqualTo(new OrderChanges(1, 1, 1));
    assertThat(repository.findByNumber(SINGLE_ITEM)).contains(moved);
    assertThat(repository.findByNumber(WITHOUT_DETAIL)).isEmpty();
  }

  @Test
  void replacingWithTheSameOrdersChangesNothing() {
    List<Order> orders = List.of(withDetail(), withoutDetail(), singleItem(), physicalStore());
    repository.replaceAll(orders);

    assertThat(repository.replaceAll(orders)).isEqualTo(new OrderChanges(0, 0, 0));
  }

  @Test
  void replacingWithNoOrdersEmptiesTheCopy() {
    repository.replaceAll(List.of(withDetail(), physicalStore()));

    assertThat(repository.replaceAll(List.of())).isEqualTo(new OrderChanges(0, 0, 2));
    assertThat(repository.findByNumber(WITH_DETAIL)).isEmpty();
  }

  @Test
  void listsTheOrdersOfTheCustomerSortedAsTextInPages() {
    repository.replaceAll(List.of(singleItem(), withoutDetail(), physicalStore(), withDetail()));

    Page<Order> first = repository.findByCustomer(MARIA, new PageRequest(0, 2));
    Page<Order> second = repository.findByCustomer(MARIA, new PageRequest(1, 2));

    // Como texto, 3010091676 va antes que 30100916760987, y los dos antes que 632005897.
    assertThat(first.content())
        .extracting(Order::number)
        .containsExactly(WITH_DETAIL, WITHOUT_DETAIL);
    assertThat(second.content()).extracting(Order::number).containsExactly(SINGLE_ITEM);
    assertThat(first.totalElements()).isEqualTo(3);
  }

  @Test
  void findsTheNumbersOfTheOrdersOfTheCustomer() {
    repository.replaceAll(List.of(singleItem(), withoutDetail(), physicalStore(), withDetail()));

    assertThat(repository.findNumbersByCustomer(MARIA))
        .containsExactly(WITH_DETAIL, WITHOUT_DETAIL, SINGLE_ITEM);
    assertThat(repository.findNumbersByCustomer(new CustomerId("sin-pedidos"))).isEmpty();
  }

  @Test
  void listsEveryOrderSortedAsText() {
    repository.replaceAll(List.of(singleItem(), withoutDetail(), physicalStore(), withDetail()));

    assertThat(repository.findAll())
        .containsExactly(physicalStore(), withDetail(), withoutDetail(), singleItem());
  }

  @Test
  void groupsTheNumbersOfTheOrdersByCustomer() {
    repository.replaceAll(List.of(singleItem(), physicalStore(), withoutDetail(), withDetail()));

    assertThat(repository.findNumbersGroupedByCustomer())
        .containsExactlyInAnyOrderEntriesOf(
            Map.of(
                MARIA, List.of(WITH_DETAIL, WITHOUT_DETAIL, SINGLE_ITEM),
                TOLUCA_CUSTOMER, List.of(PHYSICAL_STORE)));
  }
}
