package org.acme.shop.cross.problem;

import org.acme.shop.feature.order.OrderPublishService;

/** Planted violation: a Library module class using a Technology module's class (its pom depends on outbound-kafka). */
public class ProblemOrderEcho {
    public String echo(OrderPublishService.OrderMessage message) {
        return message.item();
    }
}
