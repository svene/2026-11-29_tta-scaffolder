/**
 * The language switcher in the navbar (the shell): choosing a language remembers it in the `lang` cookie for a year and
 * loads the page again in it; input not yet sent is lost. One listener on the document, since a boosted navigation
 * replaces the whole body.
 */
export function registerLanguageSwitcher(): void {
	document.addEventListener("change", (event) => {
		const select = event.target;
		if (!(select instanceof HTMLSelectElement) || !select.matches("#language select")) return;
		document.cookie = `lang=${select.value}; Path=/; SameSite=Lax; Max-Age=31536000`;
		location.reload();
	});
}
