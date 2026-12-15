package org.acme.shop.feature.order;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Emitter;

/** Planted: sends the domain value from core instead of its own message record. */
@ApplicationScoped
public class OrderPublishService implements OrderSPI {

    @Inject
    @Channel("orders-out")
    Emitter<PlacedOrder> emitter;

    @Override
    public void publish(PlacedOrder order) {
        emitter.send(order);
    }
}
