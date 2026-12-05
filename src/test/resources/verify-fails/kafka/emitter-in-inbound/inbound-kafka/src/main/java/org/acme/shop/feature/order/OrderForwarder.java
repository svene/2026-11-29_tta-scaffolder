package org.acme.shop.feature.order;

import org.eclipse.microprofile.reactive.messaging.Emitter;

/** Planted: an inbound adapter class that sends with an Emitter. */
class OrderForwarder {

    Emitter<OrderMessage> emitter;
}
