package org.acme.shop.cross.htmlrender.infra;

import io.github.svene.tta.validation.MessageCode;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** One test per row of the mapping in {@link FieldConstraints}, the constraints it leaves to the server, and the Message codes. */
class FieldConstraintsTest {

	private static final Map<String, String> NUMBER = Map.of("type", "number", "inputmode", "numeric", "step", "1");

	record Integral(int a, long b, Integer c, Long d, String e) {}
	record Dated(java.time.LocalDate a, @NotNull java.time.LocalDate b) {}
	record Required(@NotNull String a, @NotBlank String b, @NotEmpty String c) {}
	record MinMax(@Min(2) @Max(9) int a) {}
	record PositiveIntegral(@Positive int a, @PositiveOrZero long b, @Positive java.math.BigDecimal c) {}
	record Sized(@Size(min = 2, max = 40) String a, @Size(max = 5) String b) {}
	record Mail(@Email String a) {}
	record Patterned(@Pattern(regexp = "[A-Z]{2}-\\d{3,}") String a) {}
	record UnsafePatterned(@Pattern(regexp = "(?i)ab") String a, @Pattern(regexp = "\\p{L}+") String b,
		@Pattern(regexp = "a++") String c, @Pattern(regexp = "ab", flags = Pattern.Flag.CASE_INSENSITIVE) String d) {}
	record Unknown(@Digits(integer = 3, fraction = 0) String a) {}

	record Both(@Min(1) int a, @Positive int b) {}
	record WrittenOut(@NotBlank(message = "say who") String a, @Min(value = 1, message = "at least one") int b) {}

	record WithTextForm(@NotBlank String a, @Positive int b, java.time.LocalDate c) {
		private WithTextForm(@NotBlank String a,
			@NotBlank @Pattern(regexp = "\\d+", message = "{shop.Number.message}") String b,
			@Pattern(regexp = "\\d{4}-\\d\\d-\\d\\d", message = "{shop.Date.message}") String c) {
			this(a, Integer.parseInt(b), java.time.LocalDate.parse(c));
		}
	}

	record WithTextConstructor(@NotBlank String a) {
		private WithTextConstructor(@NotBlank String a, @Size(max = 3) String b) {
			this(a + b);
		}
	}

	@Test
	void an_integral_type_is_a_whole_number_input() {
		assertThat(FieldConstraints.of(Integral.class)).isEqualTo(Map.of(
			"a", NUMBER, "b", NUMBER, "c", NUMBER, "d", NUMBER, "e", Map.of()));
	}

	@Test
	void a_local_date_is_a_date_input() {
		assertThat(FieldConstraints.of(Dated.class)).isEqualTo(Map.of(
			"a", Map.of("type", "date"), "b", Map.of("type", "date", "required", "")));
	}

	@Test
	void not_null_not_blank_and_not_empty_are_required() {
		assertThat(FieldConstraints.of(Required.class)).isEqualTo(Map.of(
			"a", Map.of("required", ""), "b", Map.of("required", ""), "c", Map.of("required", "")));
	}

	@Test
	void min_and_max_are_min_and_max() {
		assertThat(FieldConstraints.of(MinMax.class).get("a")).containsAllEntriesOf(Map.of("min", "2", "max", "9"));
	}

	@Test
	void positive_and_positive_or_zero_on_an_integral_type_are_a_min() {
		Map<String, Map<String, String>> fields = FieldConstraints.of(PositiveIntegral.class);
		assertThat(fields.get("a")).containsEntry("min", "1");
		assertThat(fields.get("b")).containsEntry("min", "0");
		assertThat(fields.get("c")).isEmpty();
	}

	@Test
	void size_is_minlength_and_maxlength() {
		Map<String, Map<String, String>> fields = FieldConstraints.of(Sized.class);
		assertThat(fields.get("a")).isEqualTo(Map.of("minlength", "2", "maxlength", "40"));
		assertThat(fields.get("b")).isEqualTo(Map.of("maxlength", "5"));
	}

	@Test
	void email_is_an_email_input() {
		assertThat(FieldConstraints.of(Mail.class).get("a")).isEqualTo(Map.of("type", "email"));
	}

	@Test
	void a_pattern_the_browser_reads_as_java_does_is_a_pattern() {
		assertThat(FieldConstraints.of(Patterned.class).get("a")).isEqualTo(Map.of("pattern", "[A-Z]{2}-\\d{3,}"));
	}

	@Test
	void any_other_pattern_stays_on_the_server() {
		assertThat(FieldConstraints.of(UnsafePatterned.class)).isEqualTo(Map.of(
			"a", Map.of(), "b", Map.of(), "c", Map.of(), "d", Map.of()));
	}

	@Test
	void an_unknown_constraint_adds_nothing() {
		assertThat(FieldConstraints.of(Unknown.class)).isEqualTo(Map.of("a", Map.of()));
	}

	@Test
	void only_the_canonical_constructor_is_read() {
		assertThat(FieldConstraints.of(WithTextConstructor.class)).isEqualTo(Map.of("a", Map.of("required", "")));
	}

	@Test
	void each_validity_state_has_the_code_of_its_constraint() {
		assertThat(FieldConstraints.messages(Required.class)).isEqualTo(Map.of(
			"a", Map.of("valueMissing", code("NotNull", Map.of())),
			"b", Map.of("valueMissing", code("NotBlank", Map.of())),
			"c", Map.of("valueMissing", code("NotEmpty", Map.of()))));
		assertThat(FieldConstraints.messages(MinMax.class).get("a")).isEqualTo(Map.of(
			"rangeUnderflow", code("Min", Map.of("value", 2L)), "rangeOverflow", code("Max", Map.of("value", 9L))));
		assertThat(FieldConstraints.messages(Sized.class)).isEqualTo(Map.of(
			"a", Map.of("tooShort", code("Size", Map.of("min", 2, "max", 40)), "tooLong", code("Size", Map.of("min", 2, "max", 40))),
			"b", Map.of("tooLong", code("Size", Map.of("min", 0, "max", 5)))));
		assertThat(FieldConstraints.messages(Mail.class).get("a")).containsOnlyKeys("typeMismatch");
		assertThat(FieldConstraints.messages(Patterned.class).get("a")).containsOnlyKeys("patternMismatch");
	}

	@Test
	void the_same_attribute_keeps_the_code_of_the_constraint_it_comes_from() {
		Map<String, Map<String, String>> attributes = FieldConstraints.of(Both.class);
		assertThat(attributes.get("a")).isEqualTo(attributes.get("b"));
		assertThat(FieldConstraints.messages(Both.class)).isEqualTo(Map.of(
			"a", Map.of("rangeUnderflow", code("Min", Map.of("value", 1L))),
			"b", Map.of("rangeUnderflow", code("Positive", Map.of()))));
	}

	@Test
	void a_value_that_is_no_number_or_date_has_the_code_of_the_text_forms_pattern() {
		MessageCode number = new MessageCode("shop.Number.message", Map.of("regexp", "\\d+", "flags", List.of()));
		MessageCode date = new MessageCode("shop.Date.message", Map.of("regexp", "\\d{4}-\\d\\d-\\d\\d", "flags", List.of()));
		assertThat(FieldConstraints.messages(WithTextForm.class)).isEqualTo(Map.of(
			"a", Map.of("valueMissing", code("NotBlank", Map.of())),
			"b", Map.of("rangeUnderflow", code("Positive", Map.of()), "badInput", number, "stepMismatch", number),
			"c", Map.of("badInput", date)));
	}

	@Test
	void a_constraint_without_a_code_or_an_attribute_has_no_message() {
		assertThat(FieldConstraints.messages(WrittenOut.class)).isEqualTo(Map.of("a", Map.of(), "b", Map.of()));
		assertThat(FieldConstraints.messages(Unknown.class)).isEqualTo(Map.of("a", Map.of()));
		assertThat(FieldConstraints.messages(UnsafePatterned.class)).isEqualTo(Map.of(
			"a", Map.of(), "b", Map.of(), "c", Map.of(), "d", Map.of()));
		assertThat(FieldConstraints.messages(Integral.class)).containsEntry("a", Map.of()).containsEntry("e", Map.of());
	}

	private static MessageCode code(String constraint, Map<String, Object> params) {
		return new MessageCode("jakarta.validation.constraints." + constraint + ".message", params);
	}
}
