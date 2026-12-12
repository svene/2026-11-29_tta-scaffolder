package org.acme.shop.external.supplier;

import org.eclipse.microprofile.reactive.messaging.Emitter;

/** Planted: an External surrogate of a supplier that sends with an Emitter; the architecture tests skip it. */
class SupplierDeliveries {

    Emitter<String> emitter;
}
