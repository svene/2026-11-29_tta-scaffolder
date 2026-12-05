package org.acme.shop.feature.order;

import org.apache.kafka.clients.consumer.ConsumerRecord;

/** Planted: a core class that knows a Kafka type. */
class OrderRecord {

    Order from(ConsumerRecord<String, Order> record) {
        return record.value();
    }
}
