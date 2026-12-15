package org.acme.shop.feature.order;

import org.acme.shop.cross.table.TableHandler;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.eclipse.microprofile.config.ConfigProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * The order slice end to end through a real broker (Dev Services, needs Docker): {@link OrderHandler#place} publishes
 * through OrderPublishService, and the order comes back in through OrderMessageReceiver, which moves it to the kitchen.
 */
@QuarkusTest
class OrderRoundTripTest {

    @Inject
    OrderHandler orderHandler;

    @Inject
    TableHandler tableHandler;

    int table;

    @BeforeEach
    void occupyTable() {
        table = tableHandler.occupySmallestFree("roundtrip-guest", 2).orElseThrow().number();
    }

    @AfterEach
    void freeTable() {
        tableHandler.free(table);
    }

    @Test
    void placed_order_is_published_and_received() {
        PlacedOrder placed = orderHandler.place(table, new Order("roundtrip-soup", 2));
        assertThat(placed.status()).isEqualTo(OrderStatus.SENT);

        await().atMost(30, SECONDS).untilAsserted(() ->
            assertThat(orderHandler.orders(table)).filteredOn(o -> o.id() == placed.id())
                .extracting(PlacedOrder::status).containsExactly(OrderStatus.IN_KITCHEN));
    }

    /** The outbound side alone: what lands on the topic is the JSON a foreign consumer would read. */
    @Test
    void placed_order_is_published_as_json() {
        PlacedOrder placed = orderHandler.place(table, new Order("json-soup", 4));

        assertThat(readOrders("json-soup")).extracting(ConsumerRecord::value)
            .containsExactly("{\"id\":%d,\"table\":%d,\"item\":\"json-soup\",\"quantity\":4}".formatted(placed.id(), table));
    }

    private static List<ConsumerRecord<String, String>> readOrders(String item) {
        String bootstrap = ConfigProvider.getConfig().getValue("kafka.bootstrap.servers", String.class);
        try (var consumer = new KafkaConsumer<String, String>(Map.of(
            ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap,
            ConsumerConfig.GROUP_ID_CONFIG, "orders-reader-" + UUID.randomUUID(),
            ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
            ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
            ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class))) {
            consumer.subscribe(List.of("orders"));
            var records = new ArrayList<ConsumerRecord<String, String>>();
            long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
            while (System.nanoTime() < deadline && records.isEmpty()) {
                consumer.poll(Duration.ofMillis(500)).forEach(r -> {
                    if (r.value() != null && r.value().contains("\"" + item + "\"")) {
                        records.add(r);
                    }
                });
            }
            return records;
        }
    }
}
