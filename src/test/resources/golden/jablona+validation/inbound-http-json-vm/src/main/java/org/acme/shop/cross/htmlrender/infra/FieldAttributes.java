package org.acme.shop.cross.htmlrender.infra;

import io.github.svene.jablona.Html;
import io.github.svene.tta.i18n.runtime.Texts;
import io.github.svene.tta.validation.MessageCode;

import java.util.LinkedHashMap;
import java.util.Map;

import static io.github.svene.jablona.Html.attr;
import static io.github.svene.jablona.Html.each;

/** The attributes of a form's input that come from its {@link FieldConstraints}. */
public final class FieldAttributes {

	private FieldAttributes() {
	}

	/**
	 * Field constraints as input attributes: {@code <input name="persons" ${attrs(constraints, messages)}>}. The field also
	 * carries, per validity state it can be in, the text of the state's Message code in the User's language:
	 * {@code valueMissing} as {@code data-validity-value-missing="must not be blank"}. On {@code invalid} the
	 * form-problems extension makes it the field's message, so the browser says what the server would. A code without a
	 * message writes nothing, and the browser shows its own.
	 */
	public static Html attrs(Map<String, String> constraints, Map<String, MessageCode> messages) {
		Map<String, String> attributes = new LinkedHashMap<>(constraints);
		messages.forEach((state, message) -> {
			String text = Texts.translate(message.code(), message.params(), "");
			if (!text.isEmpty()) attributes.put("data-validity-" + state.replaceAll("([A-Z])", "-$1").toLowerCase(), text);
		});
		return each(attributes.entrySet(), attribute -> attr(attribute.getKey(), attribute.getValue()));
	}
}
