import {nameUrl} from "../../cross/htmlrender/infra/spec";

// Planted: a route the spec has no /uiroute/ path for. tsc --noEmit in mvn verify must reject it.
// It passes a query, so tsc reports the name and not the argument count.
export const planted = nameUrl("PendingBookng", {id: "1"});
