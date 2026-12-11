import {nameUrl} from "../../cross/htmlrender/infra/spec";

// Planted: a route the spec has no /uiroute/ path for. tsc --noEmit in mvn verify must reject it.
export const planted = nameUrl("ReservationPag");
