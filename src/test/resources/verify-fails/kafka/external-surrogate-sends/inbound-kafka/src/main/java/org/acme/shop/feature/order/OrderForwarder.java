package org.acme.shop.feature.order;

import org.eclipse.microprofile.reactive.messaging.Emitter;

/** Planted: an inbound adapter class that sends with an Emitter, next to the External surrogate. */
class OrderForwarder {

    Emitter<OrderMessage> emitter;
}
