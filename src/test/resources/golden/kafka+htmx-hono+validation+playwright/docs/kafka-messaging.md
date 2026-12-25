# Kafka messaging

How this project talks to Kafka, and which API to pick when you add to it. The order slice (`feature.order`) is the
reference: an order placed at a table is published to topic `orders` and consumed again by the kitchen, like a kitchen
picking up orders from a till. Delete it with the slice, keep this guide.

The rules behind it (channels and topics, unprocessable and invalid messages, sending) are defined in the TTA
repo: [Kafka](https://github.com/svene/2026-12-06_tta/blob/main/docs/technologies/kafka/README.md#rules). This guide
shows how this project realises them.

## What is generated

- **Use case in `core`:** `OrderHandler.place(int table, Order)` stores a `PlacedOrder` as `SENT` and publishes it
  through the port `OrderSPI`; `OrderHandler.receive(long id)` makes it `IN_KITCHEN` and fires the CDI event
  `OrderReceived`.
- **Outbound:** `outbound-kafka` holds `OrderPublishService implements OrderSPI`, which sends with an `Emitter` on
  channel `orders-out` to topic `orders`, as JSON (`ObjectMapperSerializer`). Its message record is nested in the service:
  modules do not depend on each other, so it cannot reuse `OrderMessage` from `inbound-kafka`; the JSON shape is the same.
- **Inbound:** `inbound-kafka` holds `OrderMessageReceiver`, which consumes topic `orders` (channel `orders-in`) with
  `@Incoming` and hands the order's id to `OrderHandler.receive`.
- **Threads:** the Receiver is `@RunOnVirtualThread`, as every blocking entry point of this project is, so a
  `@Retry` that waits holds no platform thread
  ([virtual-threads Technique](https://github.com/svene/2026-12-06_tta/blob/main/docs/techniques/virtual-threads/README.md)).
  SmallRye would then process a channel's messages concurrently and out of order;
  `smallrye.messaging.worker.<virtual-thread>.max-concurrency=1` keeps them one at a time and in order, for each
  Receiver method on its own
  ([with Quarkus](https://github.com/svene/2026-12-06_tta/blob/main/docs/techniques/virtual-threads/quarkus.md#kafka)).
  `OrderMessageReceiverTest` checks the order; `ArchitectureTest` fails the build when an entry point lacks
  `@RunOnVirtualThread` or a method is `@Blocking`.
- **Config:** `app-server/src/main/resources/application.properties` (`mp.messaging.outgoing.orders-out.*`,
  `mp.messaging.incoming.orders-in.*`). Dev Services creates topic `orders` up front, and dev and test read from the
  earliest offset, so a message sent before the consumer joined is not lost.
- **Every replica gets every push (limit):** `orders-in` is on one consumer group, so each message goes to one replica:
  the one that moves the order to the kitchen and fires `OrderReceived`, which that replica broadcasts on `/ui-events`.
  Pages open on other replicas do not hear it. This project does not fan out: the orders live in memory of one replica
  anyway. With a shared store, keep `orders-in` on the shared group (one replica processes each message) and read the
  topic a second time on a group per replica, only to broadcast
  ([Server push with Quarkus](https://github.com/svene/2026-12-06_tta/blob/main/docs/techniques/server-push/quarkus.md#fan-out-across-replicas)):
  `mp.messaging.incoming.orders-ui-in.group.id=${quarkus.uuid}` and `auto.offset.reset=latest`. Broadcast only once
  the processing replica has stored the new status, or the re-fetch shows "sent" again.
- **Dead-letter topic:** messages that cannot be deserialized go to `orders-dlq` (`failure-strategy=dead-letter-queue`,
  `fail-on-deserialization-failure=false`); a bad message never stops the channel. A message whose retries run out
  goes there too: this is the standard dead-letter queue, not fail-stop. When to choose which:
  [Kafka: Trade-offs](https://github.com/svene/2026-12-06_tta/blob/main/docs/technologies/kafka/README.md#trade-offs).
- **Validation:** a well-formed but invalid message (`Order.parse` returns `ParsedOrder.Invalid`) is logged as
  `ORDER_INVALID` and skipped: retrying it or dead-lettering it would not make it valid. A tombstone (null value)
  throws `UnprocessableMessageException`, which skips the retries and goes to `orders-dlq`.
- **UI:** each occupied table on the Restaurant page has an order form. `OrderActionReceiver` (POST
  `/tables/{number}/orders`) calls `place` and answers 204 + `HX-Trigger: OrderPlaced`: the form resets and the
  table's orders and the Kitchen page show the order as "sent". Once it came back from Kafka, `OrderEventReceiver`
  observes `OrderReceived` and broadcasts it over server-sent events (`UiEventsSSE`, GET `/ui-events`);
  the page's `hx-sse` channel and the `hx-ui-events` extension turn each message (`event: OrderReceived`,
  `data: {"id":"4711"}`) into an event on `document.body`, and the table's orders and the Kitchen page's list re-fetch
  on it (`hx-trigger="OrderPlaced from:body, OrderReceived from:body, ChannelOpened from:body"`, with
  `hx-sync="this:queue last"`) and show it as "in the kitchen". A re-fetch on the 204 alone would usually miss that
  change, since the order arrives asynchronously.
- **Broker:** `kafka.bootstrap.servers` stays unset on purpose: Quarkus Dev Services starts a broker in dev mode and
  in tests (needs Docker). In production set it to your cluster.
- **Tests:** `OrderRoundTripTest` places an order and waits until it is in the kitchen, and reads topic `orders` with a
  plain `KafkaConsumer` to check the JSON. `OrderMessageReceiverTest` plays a foreign producer (see below); it switches
  publishing off with `QuarkusMock`, so an order stays `SENT` until the test's own message names it.
- **Conventions:** `KafkaConventionsTest` in `app-server` fails the build when a consumer lacks the dead-letter
  config or `earliest` in dev and test, a `@Retry` consumer retries unprocessable
  messages, a broker address hides Dev Services, a class other than an outbound
  `*Service` sends, core uses a Kafka type, a message type comes from another module, a message record is not
  registered for reflection, or this guide loses its README link. Each failure message says what to change.

## Emitter or KafkaProducer?

**In production code, send with a SmallRye `Emitter`.** **In tests that play a foreign system, especially with messages
that are bad on purpose, send with a plain `KafkaProducer`.**

### Emitter: the application sends messages as part of what it does

- Same model as `@Incoming`: code calls `emitter.send(...)` on a channel and does not know about Kafka.
- Topic, serializer, acks and retries live in `application.properties` (`mp.messaging.outgoing.<channel>.*`), so they
  change without code changes.
- Quarkus manages the lifecycle, health checks, metrics, tracing and Dev Services.
- Supports message metadata, acknowledgement (`send` returns a `CompletionStage`) and backpressure.
- In the Triptych architecture it belongs in an outbound adapter: a `*Service` in an `outbound-kafka` module that
  implements an `*SPI` interface from `core` (`OrderPublishService`; see "Adding another message" below).

### KafkaProducer: you need Kafka itself, not the messaging abstraction

- **Tests that play an outside system.** The test sends raw bytes the way a foreign producer would, with no channel
  config and none of the application's serializers, so it does not test the app with the app's own help.
- **Sending what the abstraction will not:** tombstones (null values), malformed payloads, specific keys, partitions,
  headers or timestamps.
- **Kafka features the connector does not cover well,** e.g. transactions across several sends with fine control.
- **Code outside Quarkus messaging:** tools, migration scripts, admin utilities.
- **The cost:** you configure, close and handle errors yourself, and you get no config-driven channels, health
  checks or tracing.

### In tests

- **The app's own Emitter** (as `OrderRoundTripTest` does through `OrderHandler.place`) or SmallRye's `InMemoryConnector`: fine for the app's own happy path
  with well-formed messages; short and inside the framework.
- **Plain `KafkaProducer`:** better when the test plays the outside world. `OrderMessageReceiverTest` does this: it
  builds a producer from `kafka.bootstrap.servers` (set by Dev Services) with `StringSerializer`s, so it needs no
  extra config, can send `{not json` and tombstones, and reads `orders-dlq` with a plain
  `KafkaConsumer`.
- **`KafkaCompanion`** (`quarkus-test-kafka-companion`) wraps a plain producer and consumer for tests and would shorten
  topic-reading helpers. This project does not use it, to avoid the extra dependency.

## Adding another message

Follow the order slice:

1. **Port in `core`:** a public interface `*SPI` that the handler calls. `ArchitectureTest` keeps inbound adapters
   from injecting it: they go through the handler.
2. **Adapter in `outbound-kafka`:** a `*Service` implementing the SPI with an injected `@Channel("...-out") Emitter<...>`
   and its own message record. Annotate that record, and every record nested in it, with `@RegisterForReflection`:
   Quarkus registers only the channel's own type, so a native image could not read or write the nested ones.
   `KafkaConventionsTest` checks it, in `inbound-kafka` too.
3. **Config:** `mp.messaging.outgoing.<channel>.connector=smallrye-kafka`, `.topic=...` and a JSON serializer
   (`io.quarkus.kafka.client.serialization.ObjectMapperSerializer`).
4. **Tests:** read the topic with a plain `KafkaConsumer`; the receiving side keeps its `KafkaProducer` test.
