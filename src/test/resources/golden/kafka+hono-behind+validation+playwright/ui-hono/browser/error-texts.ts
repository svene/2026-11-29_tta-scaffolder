/**
 * The texts this bundle shows. The Render server translates them: the shell carries them as `data-` attributes of
 * `#error-banner`. Read at each use: a boosted navigation replaces the whole body.
 */
export function errorText(name: "forbidden" | "server" | "request" | "unexpected"): string {
	return document.getElementById("error-banner")?.dataset[name] ?? "";
}
