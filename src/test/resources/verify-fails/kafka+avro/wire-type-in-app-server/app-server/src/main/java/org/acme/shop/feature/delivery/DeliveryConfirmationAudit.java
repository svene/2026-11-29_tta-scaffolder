package org.acme.shop.feature.delivery;

import jakarta.enterprise.context.ApplicationScoped;

/** Planted: the outbound Wire type used outside its Technology module (outbound-kafka). */
@ApplicationScoped
public class DeliveryConfirmationAudit {

    public String describe(DeliveryConfirmation confirmation) {
        return confirmation.getProductName() + " x" + confirmation.getQuantity();
    }
}
