package mx.com.liverpool.customerorders.order.adapter.in.web;

import mx.com.liverpool.customerorders.contract.SyncApi;
import mx.com.liverpool.customerorders.contract.model.SyncRunDto;
import mx.com.liverpool.customerorders.order.application.port.in.SynchronizeOrders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * Atiende {@code POST /api/v1/sync}: la sincronización a demanda con el sistema de pedidos.
 *
 * <p>Responde cuando ya terminaron la sincronización y el recálculo de {@code orders} en cada
 * cliente, así que la siguiente consulta ya ve los cambios.
 */
@RestController
public class SyncController implements SyncApi {

  private final SynchronizeOrders orderSync;

  /**
   * Crea el controlador.
   *
   * @param orderSync el caso de uso que sincroniza la copia local
   */
  public SyncController(SynchronizeOrders orderSync) {
    this.orderSync = orderSync;
  }

  @Override
  public ResponseEntity<SyncRunDto> synchronizeOrders() {
    return ResponseEntity.ok(OrderWebMapper.toDto(orderSync.synchronize()));
  }
}
