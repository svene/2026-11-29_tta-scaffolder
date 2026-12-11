import {RouteDefinition} from "../infra/route-types";
import {nameUrl} from "./api";
import {UiRouteName} from "../generated/types/vm-types";
import {ReservationPage} from "../../../feature/reservation/reservation-page";
import {ReservationList} from "../../../feature/reservation/reservation-list";
import {ReservationForm} from "../../../feature/reservation/reservation-form";

/**
 * Every component route: the URL a template uses in `hx-get`, and the template that renders the route's view model.
 *
 * `satisfies Record<UiRouteName, RouteDefinition>` checks the keys against the Java UiRouteName enum (generated into
 * vm-types.d.ts), so a missing or misspelled route breaks `tsc --noEmit`.
 */
export const routes = {
	ReservationPage: {url: () => nameUrl("ReservationPage"), render: ReservationPage},
	ReservationList: {url: () => nameUrl("ReservationList"), render: ReservationList},
	ReservationForm: {url: () => nameUrl("ReservationForm"), render: ReservationForm},
} satisfies Record<UiRouteName, RouteDefinition>;
