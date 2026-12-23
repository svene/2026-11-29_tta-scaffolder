package org.acme.shop.cross.htmlrender.app;

/**
 * The events the action receivers send in {@code HX-Trigger} or the server pushes over {@code /ui-events} (or the
 * browser fires itself: {@code ChannelOpened}), as Java constants. The spec (inbound-http-json-vm.yaml) is the source
 * of truth: its {@code HX-Trigger} enums and the {@code UiPushEvent} enum. Templates write the constant,
 * {@code hx-trigger="${OrderPlaced} from:body"}, the contract tests check every header an action receiver sends against
 * the enum, and WireTypeStructureTest checks these constants against both.
 */
public enum UiEventName {
    /** A request was stored, still pending: in HX-Trigger for the acting page, and pushed for every other one. */
    ReservationAccepted,
    /** Pushed over server-sent events (see ReservationEventReceiver) once a request is decided, also when declined. */
    ReservationConfirmed,
    GuestsLeft,
    OrderPlaced,
    /** Fired by the browser (hx-ui-events) each time /ui-events opens, the first time included: components catch up. */
    ChannelOpened,
    /** Dev only, pushed over server-sent events with the build id in the data: the page reloads when the id changes. */
    DevReload,
    /** Pushed over server-sent events (see OrderEventReceiver), not sent in a response header. */
    OrderReceived,
}
