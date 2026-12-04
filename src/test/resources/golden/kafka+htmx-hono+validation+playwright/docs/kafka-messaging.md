# Kafka messaging

How this project talks to Kafka, and which API to pick when you add to it. The reservation slice (`feature.reservation`) is
the reference; delete it with the slice, keep this guide.

## What is generated

- **Inbound:** `inbound-kafka` holds `ReservationMessageReceiver`, which consumes topic `reservation` (channel `reservation-in`)
  with `@Incoming` and hands a `Reservation` to `ReservationHandler.accept`. Its config is in
  `app-server/src/main/resources/application.properties` (`mp.messaging.incoming.reservation-in.*`).
- **Dead-letter topic:** messages that cannot be deserialized go to `reservation-dlq` (`failure-strategy=dead-letter-queue`,
  `fail-on-deserialization-failure=false`); a bad message never stops the channel.
- **Validation:** a well-formed but invalid message (`Reservation.parse` returns `ParsedReservation.Invalid`) is logged as
  `RESERVATION_INVALID` and skipped: retrying it or dead-lettering it would not make it valid. A tombstone (null value)
  throws `UnprocessableMessageException`, which skips the retries and goes to `reservation-dlq`.
- **Outbound:** nothing yet. There is no `outbound-kafka` module and no outgoing channel.
- **Broker:** `kafka.bootstrap.servers` stays unset on purpose: Quarkus Dev Services starts a broker in dev mode and
  in tests (needs Docker).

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
  implements an `*SPI` interface from `core` (see "Adding an outbound message" below).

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

- **Emitter** (on a test-only outgoing channel) or SmallRye's `InMemoryConnector`: fine for the app's own happy path
  with well-formed messages; short and inside the framework.
- **Plain `KafkaProducer`:** better when the test plays the outside world. `ReservationMessageReceiverTest` does this: it
  builds a producer from `kafka.bootstrap.servers` (set by Dev Services) with `StringSerializer`s, so it needs no
  extra config, can send `{not json` and tombstones, and reads `reservation-dlq` with a plain
  `KafkaConsumer`.
- **`KafkaCompanion`** (`quarkus-test-kafka-companion`) wraps a plain producer and consumer for tests and would shorten
  topic-reading helpers. This project does not use it, to avoid the extra dependency.

## Adding an outbound message

What sending a message from a use case takes, e.g. publishing every reservation the UI submits:

1. **Port in `core`:** a public interface `ReservationSPI` (e.g. `void publish(Reservation reservation)`) that the handler
   calls. `ArchitectureTest` already checks `*SPI` names; the rule allows none to exist yet.
2. **Adapter module `outbound-kafka`:** a `ReservationPublishService implements ReservationSPI` with an injected
   `@Channel("reservation-out") Emitter<...>`. The message type is its own record in that module: modules do not
   depend on each other, so it cannot reuse `ReservationMessage` from `inbound-kafka`; keep the JSON shape the same.
3. **Config:** `mp.messaging.outgoing.reservation-out.connector=smallrye-kafka`, `.topic=...` and a JSON serializer
   (e.g. `io.quarkus.kafka.client.serialization.ObjectMapperSerializer`).
4. **Tests:** the adapter's test reads the topic with a plain `KafkaConsumer`; the receiving side keeps its
   `KafkaProducer` test.

### Round trip through Kafka (UI → topic → receiver → UI)

If the application consumes its own messages, e.g. a UI submission is published and only shown once
`ReservationMessageReceiver` has accepted it:

- Split the use case: `submit(Reservation)` (inbound HTTP → publish via the SPI) and `accept(Reservation)` (inbound Kafka →
  store). Decide whether the JSON API goes through Kafka too.
- The UI can no longer re-fetch on the 204: the message arrives asynchronously, so an immediate re-fetch usually
  misses it. Push the update instead (server-sent events from Quarkus plus htmx's SSE extension, fired when the
  receiver has accepted), poll, or show the entry as pending until it arrives.
