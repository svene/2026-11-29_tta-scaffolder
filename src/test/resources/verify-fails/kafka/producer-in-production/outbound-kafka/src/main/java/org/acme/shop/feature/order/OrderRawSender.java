package org.acme.shop.feature.order;

import org.apache.kafka.clients.producer.KafkaProducer;

/** Planted: sends with a plain KafkaProducer in production code. */
class OrderRawSender {

    KafkaProducer<String, String> producer;
}
