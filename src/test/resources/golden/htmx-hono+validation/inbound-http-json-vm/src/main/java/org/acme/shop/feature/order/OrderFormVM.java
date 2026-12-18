package org.acme.shop.feature.order;

import io.quarkus.runtime.annotations.RegisterForReflection;
import org.acme.shop.cross.htmlrender.infra.FieldConstraints;

import java.util.Map;

/**
 * View model of the OrderForm route: the table that orders, and the Field constraints, input attributes per field
 * name, which the template spreads onto each input with {@code attrs(...)} so the browser blocks what it can before a
 * request is sent. Nothing else: a rejected submit keeps the form as typed, and the form-problems extension shows the
 * server's violations on its fields. They are read from the constraints of {@link Order}, so the form and
 * {@code parse()} cannot drift.
 */
@RegisterForReflection
public record OrderFormVM(int table, Map<String, Map<String, String>> constraints) {

	private static final Map<String, Map<String, String>> CONSTRAINTS = FieldConstraints.of(Order.class);

	public static OrderFormVM of(int table) {
		return new OrderFormVM(table, CONSTRAINTS);
	}
}
