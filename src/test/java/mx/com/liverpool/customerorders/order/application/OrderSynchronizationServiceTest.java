package mx.com.liverpool.customerorders.order.application;

import static mx.com.liverpool.customerorders.order.OrderFixtures.PHYSICAL_STORE;
import static mx.com.liverpool.customerorders.order.OrderFixtures.WITH_DETAIL;
import static mx.com.liverpool.customerorders.order.OrderFixtures.physicalStore;
import static mx.com.liverpool.customerorders.order.OrderFixtures.singleItem;
import static mx.com.liverpool.customerorders.order.OrderFixtures.withDetail;
import static mx.com.liverpool.customerorders.order.OrderFixtures.withoutDetail;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import mx.com.liverpool.customerorders.order.application.event.OrdersSynchronized;
import mx.com.liverpool.customerorders.order.application.port.in.OrderSystemUnavailableException;
import mx.com.liverpool.customerorders.order.application.port.in.SyncInProgressException;
import mx.com.liverpool.customerorders.order.application.port.in.SyncRun;
import mx.com.liverpool.customerorders.order.application.port.out.DownloadedOrders;
import mx.com.liverpool.customerorders.order.application.port.out.OrderSystemException;
import mx.com.liverpool.customerorders.order.domain.Order;
import mx.com.liverpool.customerorders.order.domain.Store;
import org.junit.jupiter.api.Test;

/** Sincronización de la copia local, con fakes en memoria de todos los puertos. */
class OrderSynchronizationServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-04T20:00:00Z");

  private final FakeOrderSystem orderSystem = new FakeOrderSystem();
  private final InMemoryOrderRepository orders = new InMemoryOrderRepository();
  private final InMemorySyncRunRepository runs = new InMemorySyncRunRepository();
  private final FakeSyncLock lock = new FakeSyncLock();
  private final RecordingOrderEvents events = new RecordingOrderEvents();
  private final RecordingSyncMonitor monitor = new RecordingSyncMonitor();
  private final OrderSynchronizationService service =
      new OrderSynchronizationService(
          orderSystem, orders, runs, lock, events, monitor, Clock.fixed(NOW, ZoneOffset.UTC));

  @Test
  void copiesTheOrdersAndReportsTheRun() {
    orderSystem.willReturn(
        new DownloadedOrders(List.of(withDetail(), withoutDetail(), singleItem()), 4, 1));

    SyncRun run = service.synchronize();

    assertThat(run).isEqualTo(new SyncRun(NOW, NOW, 4, 3, 0, 0, 1, 3));
    assertThat(orders.findByNumber(WITH_DETAIL)).contains(withDetail());
    assertThat(service.lastSuccessfulRun()).contains(run);
    assertThat(monitor.succeeded()).containsExactly(run);
    assertThat(events.published()).containsExactly(new OrdersSynchronized(run));
  }

  @Test
  void countsWhatChangedSinceThePreviousRun() {
    orderSystem.willReturn(List.of(withDetail(), withoutDetail(), physicalStore()));
    service.synchronize();
    Order moved = withStore(withDetail(), "Liverpool Perisur");
    orderSystem.willReturn(List.of(moved, withoutDetail(), singleItem()));

    SyncRun run = service.synchronize();

    assertThat(run.inserted()).isEqualTo(1);
    assertThat(run.updated()).isEqualTo(1);
    assertThat(run.deleted()).isEqualTo(1);
    assertThat(orders.findByNumber(WITH_DETAIL)).contains(moved);
    assertThat(orders.findByNumber(PHYSICAL_STORE)).isEmpty();
  }

  @Test
  void anIdenticalDownloadChangesNothing() {
    orderSystem.willReturn(List.of(withDetail(), physicalStore()));
    service.synchronize();

    SyncRun run = service.synchronize();

    assertThat(run.inserted() + run.updated() + run.deleted()).isZero();
    assertThat(events.published()).hasSize(2);
  }

  @Test
  void keepsTheLastGoodCopyWhenTheOrderSystemFails() {
    orderSystem.willReturn(List.of(withDetail()));
    SyncRun good = service.synchronize();
    orderSystem.willFail("mockapi respondió 503.");

    assertThatThrownBy(service::synchronize)
        .isInstanceOf(OrderSystemUnavailableException.class)
        .hasCauseInstanceOf(OrderSystemException.class);
    assertThat(service.lastSuccessfulRun()).contains(good);
    assertThat(orders.findByNumber(WITH_DETAIL)).isPresent();
    assertThat(runs.failures()).containsExactly("mockapi respondió 503.");
    assertThat(monitor.failures()).hasSize(1);
    assertThat(events.published()).hasSize(1);
  }

  @Test
  void refusesToRunWhileAnotherRunHoldsTheLock() {
    lock.heldByAnother(true);

    assertThatThrownBy(service::synchronize).isInstanceOf(SyncInProgressException.class);
    assertThat(orderSystem.downloads()).isZero();
    assertThat(runs.failures()).isEmpty();
  }

  @Test
  void recordsAnUnexpectedFailureAndRethrowsIt() {
    orderSystem.willReturn(List.of(withDetail()));
    IllegalStateException databaseDown = new IllegalStateException("MongoDB no responde");
    orders.failNextReplace(databaseDown);

    assertThatThrownBy(service::synchronize).isSameAs(databaseDown);
    assertThat(runs.failures()).containsExactly("Error inesperado: IllegalStateException.");
    assertThat(monitor.failures()).containsExactly("Error inesperado: IllegalStateException.");
    assertThat(events.published()).isEmpty();
  }

  @Test
  void keepsTheOriginalFailureWhenItCannotBeSaved() {
    orderSystem.willFail("El sistema de pedidos no respondió a tiempo.");
    runs.failSavingFailures(new IllegalStateException("MongoDB no responde"));

    assertThatThrownBy(service::synchronize)
        .isInstanceOf(OrderSystemUnavailableException.class)
        .satisfies(error -> assertThat(error.getCause().getSuppressed()).hasSize(1));
  }

  @Test
  void hasNoSuccessfulRunBeforeTheFirstSynchronization() {
    assertThat(service.lastSuccessfulRun()).isEmpty();
  }

  private static Order withStore(Order order, String storeName) {
    return new Order(
        order.number(),
        order.customerId(),
        order.salesChannel(),
        order.estimatedDeliveryDate(),
        new Store(storeName),
        order.items());
  }
}
