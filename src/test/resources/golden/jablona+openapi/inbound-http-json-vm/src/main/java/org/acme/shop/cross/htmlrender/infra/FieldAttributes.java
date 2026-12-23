package org.acme.shop.cross.htmlrender.infra;

import io.github.svene.jablona.Html;

import java.util.Map;

import static io.github.svene.jablona.Html.attr;
import static io.github.svene.jablona.Html.each;

/** The attributes of a form's input that come from its Field constraints, which the View model carries. */
public final class FieldAttributes {

	private FieldAttributes() {
	}

	/** Field constraints as input attributes: {@code <input name="persons" ${attrs(constraints)}>}. */
	public static Html attrs(Map<String, String> constraints) {
		return each(constraints.entrySet(), constraint -> attr(constraint.getKey(), constraint.getValue()));
	}
}
