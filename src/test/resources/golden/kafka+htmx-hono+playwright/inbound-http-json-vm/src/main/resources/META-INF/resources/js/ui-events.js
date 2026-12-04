// Fires every event the server pushes over /ui-events (cross.htmlrender.infra.UiEventsSSE) on document.body, where
// components listen with hx-trigger="<event> from:body", just as for an HX-Trigger response header. EventSource
// reconnects by itself when the server restarts.
new EventSource("/ui-events").addEventListener("message", (e) =>
	document.body.dispatchEvent(new CustomEvent(e.data, {bubbles: true})));
