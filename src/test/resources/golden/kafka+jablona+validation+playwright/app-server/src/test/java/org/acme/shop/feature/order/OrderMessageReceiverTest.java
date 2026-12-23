package org.acme.shop.feature.order;

import org.acme.shop.cross.table.TableHandler;
import io.quarkus.test.junit.QuarkusMock;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.Header;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.eclipse.microprofile.config.ConfigProvider;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.stream.LongStream;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Drives the order consumer through a real broker (Dev Services, needs Docker). A plain Kafka producer with raw
 * String serdes, so the test sends exactly the bytes a foreign producer would, and needs no channel config. Publishing
 * is switched off ({@link QuarkusMock}), so a placed order stays {@link OrderStatus#SENT} until the test's own message
 * names it.
 * <p>
 * Validation: each bad-input case sends bad message(s), then a valid one that still has to be accepted: a bad
 * message must never stop the channel. The raw serdes let the test send what no well-behaved producer would, and a
 * plain consumer reads the dead-letter topic.
 */
@QuarkusTest
class OrderMessageReceiverTest {

    static final String TOPIC = "orders";
    static final String DLQ = "orders-dlq";

    static KafkaProducer<String, String> producer;
    static String bootstrap;

    @Inject
    OrderHandler orderHandler;

    @Inject
    TableHandler tableHandler;

    int table;

    @BeforeAll
    static void createProducer() {
        bootstrap = ConfigProvider.getConfig().getValue("kafka.bootstrap.servers", String.class);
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
        PlacedOrder placed = place("kafka-soup");

        send(message(placed.id(), "kafka-soup", "3"));

        awaitStatus(placed.id(), OrderStatus.IN_KITCHEN);
    }

    @Test
    void invalid_message_is_skipped_not_dead_lettered() throws Exception {
        PlacedOrder invalid = place("kafka-invalid");
        PlacedOrder valid = place("kafka-valid");

        send(message(invalid.id(), "kafka-invalid", "abc"));
        send(message(valid.id(), "kafka-valid", "2"));

        awaitStatus(valid.id(), OrderStatus.IN_KITCHEN);
        assertThat(status(invalid.id())).isEqualTo(OrderStatus.SENT);
        assertThat(readDlq(r -> true, 0)).extracting(ConsumerRecord::value)
            .noneMatch(value -> value != null && value.contains("kafka-invalid"));
    }

    @Test
    void undeserializable_message_goes_to_dlq_and_channel_keeps_consuming() throws Exception {
        PlacedOrder after = place("kafka-after-garbage");

        send("{not json");
        send(message(after.id(), "kafka-after-garbage", "1"));

        awaitStatus(after.id(), OrderStatus.IN_KITCHEN);
        var dead = readDlq(r -> "{not json".equals(r.value()), 1);
        assertThat(header(dead.getFirst(), "dead-letter-topic")).isEqualTo(TOPIC);
        assertThat(header(dead.getFirst(), "dead-letter-reason")).isNotBlank();
    }

    @Test
    void tombstone_goes_to_dlq_and_channel_keeps_consuming() throws Exception {
        PlacedOrder after = place("kafka-after-tombstone");

        send(null);
        send(message(after.id(), "kafka-after-tombstone", "1"));

        awaitStatus(after.id(), OrderStatus.IN_KITCHEN);
        // The dead-letter queue's ObjectMapperSerializer writes the null payload as JSON "null", not as a tombstone.
        var dead = readDlq(r -> "null payload (tombstone)".equals(header(r, "dead-letter-reason")), 1);
        assertThat(dead.getFirst().value()).isEqualTo("null");
    }

    /**
     * The Receiver runs on a virtual thread, where SmallRye processes messages concurrently unless
     * {@code max-concurrency=1} caps it (application.properties). The handler is slow on purpose, so that without the
     * cap the messages overlap.
     * <p>
     * Kafka delivers at least once: a rebalance during the test can bring a message a second time, also after later
     * ones. So the order is that of the first deliveries, and the test waits for the last message, not for a count.
     */
    @Test
    void messages_are_processed_one_at_a_time_in_order() throws Exception {
        List<Long> received = new CopyOnWriteArrayList<>();
        AtomicInteger inFlight = new AtomicInteger();
        AtomicInteger maxInFlight = new AtomicInteger();
        QuarkusMock.installMockForType(new OrderHandler() {
            @Override
            public void receive(long id) {
                maxInFlight.accumulateAndGet(inFlight.incrementAndGet(), Math::max);
                try {
                    Thread.sleep(50);
                } catch (InterruptedException e) {
                    throw new IllegalStateException(e);
                }
                if (id > 1000) {
                    received.add(id);
                }
                inFlight.decrementAndGet();
            }
        }, OrderHandler.class);
        // Ids no other test sends: a message that an earlier test left on the topic must not count.
        List<Long> sent = LongStream.rangeClosed(1001, 1010).boxed().toList();

        for (long id : sent) {
            send(message(id, "kafka-order", "1"));
        }

        await().atMost(30, SECONDS).until(() -> received.contains(sent.getLast()));
        assertThat(received.stream().distinct()).containsExactlyElementsOf(sent);
        assertThat(maxInFlight).hasValue(1);
    }

    private PlacedOrder place(String item) {
        PlacedOrder placed = orderHandler.place(table, new Order(item, 1));
        assertThat(placed.status()).isEqualTo(OrderStatus.SENT);
        return placed;
    }

    /** Quantity as text, as a foreign producer may send it; the receiver parses it. */
    private String message(long id, String item, String quantity) {
        return "{\"id\": %d, \"table\": %d, \"item\": \"%s\", \"quantity\": \"%s\"}".formatted(id, table, item, quantity);
    }

    private static void send(String value) throws Exception {
        producer.send(new ProducerRecord<>(TOPIC, value)).get();
    }

    private void awaitStatus(long id, OrderStatus status) {
        await().atMost(30, SECONDS).untilAsserted(() -> assertThat(status(id)).isEqualTo(status));
    }

    private OrderStatus status(long id) {
        return orderHandler.orders().stream().filter(o -> o.id() == id).findFirst().orElseThrow().status();
    }

    /**
     * The dead-letter records that match, once at least {@code expected} do; with {@code expected} 0, everything
     * that matches within a few seconds.
     */
    private static List<ConsumerRecord<String, String>> readDlq(Predicate<ConsumerRecord<String, String>> matching, int expected) {
        try (var consumer = new KafkaConsumer<String, String>(Map.of(
            ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrap,
            ConsumerConfig.GROUP_ID_CONFIG, "dlq-reader-" + UUID.randomUUID(),
            ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
            ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
            ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class))) {
            consumer.subscribe(List.of(DLQ));
            var records = new ArrayList<ConsumerRecord<String, String>>();
            long deadline = System.nanoTime() + Duration.ofSeconds(expected == 0 ? 3 : 30).toNanos();
            while (System.nanoTime() < deadline && (expected == 0 || records.size() < expected)) {
                consumer.poll(Duration.ofMillis(500)).forEach(r -> {
                    if (matching.test(r)) {
                        records.add(r);
                    }
                });
            }
            assertThat(records).hasSizeGreaterThanOrEqualTo(expected);
            return records;
        }
    }

    private static String header(ConsumerRecord<String, String> record, String name) {
        Header header = record.headers().lastHeader(name);
        return header == null ? null : new String(header.value(), StandardCharsets.UTF_8);
    }
}
