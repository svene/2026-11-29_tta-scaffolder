package org.acme.shop.cross.kafka;

import org.acme.shop.feature.order.OrderPublishService;

/** Planted violation: a Library module class using a Technology module's class (its pom depends on outbound-kafka). */
public class OrderEcho {
    public String echo(OrderPublishService.OrderMessage message) {
        return message.item();
    }
}
