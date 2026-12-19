import {formatNumber} from "../../cross/htmlrender/infra/i18n";

/** "Smith, 1 person", "Smith, 2 persons". */
export const guestsText = (name: string, persons: number): string =>
	`${name}, ${formatNumber(persons)} ${persons === 1 ? "person" : "persons"}`;

/** "Table 3 (4 seats): Miller, 3 persons", or "Table 1 (2 seats): free" without a name. */
export const tableText = (table: {number: number; seats: number; name: string | null; persons: number}): string =>
	`Table ${formatNumber(table.number)} (${formatNumber(table.seats)} seats): `
	+ (table.name === null ? "free" : guestsText(table.name, table.persons));
