package org.acme.shop.feature.order;

import org.acme.shop.cross.table.TableHandler;
import io.quarkus.test.junit.QuarkusMock;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.eclipse.microprofile.config.ConfigProvider;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Drives the order consumer through a real broker (Dev Services, needs Docker). A plain Kafka producer with raw
 * String serdes, so the test sends exactly the bytes a foreign producer would, and needs no channel config. Publishing
 * is switched off ({@link QuarkusMock}), so a placed order stays {@link OrderStatus#SENT} until the test's own message
 * names it.
 */
@QuarkusTest
class OrderMessageReceiverTest {

    static final String TOPIC = "orders";

    static KafkaProducer<String, String> producer;

    @Inject
    OrderHandler orderHandler;

    @Inject
    TableHandler tableHandler;

    int table;

    @BeforeAll
    static void createProducer() {
        String bootstrap = ConfigProvider.getConfig().getValue("kafka.bootstrap.servers", String.class);
        producer = new KafkaProducer<>(Map.of(
            ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap,
            ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
            ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class));
    }

    @AfterAll
    static void closeProducer() {
        producer.close();
    }

    @BeforeEach
    void occupyTableWithoutPublishing() {
        QuarkusMock.installMockForType(new OrderPublishService() {
            @Override
            public void publish(PlacedOrder order) {
            }
        }, OrderSPI.class);
        table = tableHandler.occupySmallestFree("kafka-guest", 2).orElseThrow().number();
    }

    @AfterEach
    void freeTable() {
        tableHandler.free(table);
    }

    @Test
    void valid_message_moves_the_order_to_the_kitchen() throws Exception {
        PlacedOrder placed = orderHandler.place(table, new Order("kafka-soup", 3));
        assertThat(placed.status()).isEqualTo(OrderStatus.SENT);

        send(message(placed));

        awaitStatus(placed.id(), OrderStatus.IN_KITCHEN);
    }

    static String message(PlacedOrder order) {
        return "{\"id\": %d, \"table\": %d, \"item\": \"%s\", \"quantity\": %d}"
            .formatted(order.id(), order.table(), order.item(), order.quantity());
    }

    static void send(String value) throws Exception {
        producer.send(new ProducerRecord<>(TOPIC, value)).get();
    }

    void awaitStatus(long id, OrderStatus status) {
        await().atMost(30, SECONDS).untilAsserted(() -> assertThat(status(id)).isEqualTo(status));
    }

    OrderStatus status(long id) {
        return orderHandler.orders().stream().filter(o -> o.id() == id).findFirst().orElseThrow().status();
    }
}
