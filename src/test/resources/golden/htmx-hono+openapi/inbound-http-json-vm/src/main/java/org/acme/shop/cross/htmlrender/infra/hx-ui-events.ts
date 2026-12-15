declare const htmx: any;

/**
 * Registers the `ui-events` htmx 4 extension, for the element that opens the push channel
 * (`<div hx-sse:connect="/ui-events" hx-ui-events></div>`, outside every swap target; `hx-sse` does the connecting).
 * Server push is a signal, never content: each named SSE message is a UI event.
 *
 * - It fires the event on `document.body`, with the parsed data as `detail` (`event: OrderReceived`,
 *   `data: {"id":"4711"}`), where components listen with `hx-trigger="OrderReceived from:body"`, just as for an
 *   `HX-Trigger` response header, and filter with `OrderReceived[detail.id==='4711'] from:body`. hx-sse's own
 *   dispatch (on the channel element, with the SSE `id:` field) is cancelled.
 * - It fires `ChannelOpened` on `document.body` each time the channel opens, the first time included: components that
 *   list it in their trigger catch up on what they missed while it was down.
 * - `DevReload` (sent in development only) carries the build id: the page reloads when it differs from the one it
 *   first saw. Production never sends it.
 *
 * Gotcha: load it after htmx.js and ext/hx-sse.js, neither deferred, like every extension.
 */
export function registerUiEventsExtension(): void {
	let api: any;
	let buildId: string | undefined;
	const on = (elt: Element | null) => !!elt && api.attributeValue(elt, "hx-ui-events") != null;

	htmx.registerExtension("ui-events", {
		init: (internalAPI: any) => {
			api = internalAPI;
		},

		htmx_sse_before_message: (elt: Element, detail: any) => {
			if (!on(elt)) return;
			const message = detail.message;
			if (!message.event) return; // unnamed messages swap content: leave them to hx-sse
			let data: unknown = {};
			try {
				data = message.data ? JSON.parse(message.data) : {};
			} catch {
				// a bare name: no id
			}
			if (typeof data !== "object" || data === null || Array.isArray(data)) data = {};
			if (message.event === "DevReload") {
				const id = (data as {id?: unknown}).id;
				if (buildId !== undefined && id !== buildId) location.reload();
				buildId ??= typeof id === "string" ? id : undefined;
			}
			htmx.trigger(document.body, message.event, data);
			return false; // hx-sse skips its own dispatch
		},

		htmx_sse_after_connection: (elt: Element) => {
			if (on(elt)) htmx.trigger(document.body, "ChannelOpened", {});
		},
	});
}
