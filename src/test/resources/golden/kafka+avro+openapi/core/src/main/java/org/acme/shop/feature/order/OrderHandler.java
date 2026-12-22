package org.acme.shop.feature.order;

import org.acme.shop.cross.table.TableFreed;
import org.acme.shop.cross.table.TableHandler;
import org.acme.shop.cross.table.TableNotOccupied;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A sample use case with a round trip through Kafka: the guests at an occupied table order, the kitchen receives the
 * order. The two halves only meet through the broker: {@link #place} stores the order as {@link OrderStatus#SENT} and
 * publishes it through {@link OrderSPI} (to topic "orders"), and OrderMessageReceiver in inbound-kafka consumes that
 * topic and calls {@link #receive}, which makes it {@link OrderStatus#IN_KITCHEN}. When the guests leave, their table's
 * orders go. Its public methods are its inbound port. Replace it with your own feature slice.
 */
@ApplicationScoped
public class OrderHandler {

    private static final Logger LOG = Logger.getLogger(OrderHandler.class);

    /** Every order of an occupied table, oldest first. Stands in for an SPI that would store them. */
    private final List<PlacedOrder> orders = new ArrayList<>();

    private final AtomicLong ids = new AtomicLong();

    @Inject
    TableHandler tableHandler;

    @Inject
    OrderSPI orderSPI;

    @Inject
    Event<OrderReceived> orderReceived;

    /**
     * Takes an {@link Order}, never raw input. Throws {@code UnknownTable} for a table number that does not exist and
     * {@link TableNotOccupied} if nobody sits at the table.
     */
    public PlacedOrder place(int table, Order order) {
        PlacedOrder placed;
        synchronized (this) { // with the check inside, a table freed meanwhile cannot keep a stray order
            if (!tableHandler.isOccupied(table)) {
                throw new TableNotOccupied(table);
            }
            placed = new PlacedOrder(ids.incrementAndGet(), table, order.item(), order.quantity(),
                OrderStatus.SENT, Instant.now());
            orders.add(placed);
        }
        LOG.infof("ORDER_PLACED id=%d table=%d item=%s quantity=%d status=%s",
            placed.id(), table, order.item(), order.quantity(), placed.status());
        orderSPI.publish(placed);
        return placed;
    }

    /**
     * The kitchen's side: the order has arrived, so it becomes {@link OrderStatus#IN_KITCHEN} and {@link OrderReceived}
     * is fired. An id that is no longer there (the guests have left) or already in the kitchen is skipped.
     */
    public void receive(long id) {
        Optional<PlacedOrder> received;
        synchronized (this) {
            received = orders.stream().filter(o -> o.id() == id && o.status() == OrderStatus.SENT).findFirst()
                .map(o -> new PlacedOrder(o.id(), o.table(), o.item(), o.quantity(), OrderStatus.IN_KITCHEN, o.placedAt()));
            received.ifPresent(r -> orders.replaceAll(o -> o.id() == id ? r : o));
        }
        received.ifPresentOrElse(
            order -> {
                LOG.infof("ORDER_IN_KITCHEN id=%d table=%d item=%s quantity=%d", id, order.table(), order.item(), order.quantity());
                orderReceived.fire(new OrderReceived(id));
            },
            () -> LOG.infof("ORDER_RECEIVE_SKIPPED id=%d reason=unknown-or-already-in-kitchen", id));
    }

    /** The guests have left: their table's orders go. */
    void onTableFreed(@Observes TableFreed freed) {
        int removed;
        synchronized (this) {
            int before = orders.size();
            orders.removeIf(o -> o.table() == freed.number());
            removed = before - orders.size();
        }
        LOG.infof("ORDERS_REMOVED table=%d count=%d", freed.number(), removed);
    }

    /** Every order of an occupied table, oldest first. */
    public synchronized List<PlacedOrder> orders() {
        return List.copyOf(orders);
    }

    /** This table's orders, oldest first. */
    public synchronized List<PlacedOrder> orders(int table) {
        return orders.stream().filter(o -> o.table() == table).toList();
    }
}
