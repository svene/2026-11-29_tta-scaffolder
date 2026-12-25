import {routes} from "../../routes";

/** Planted violation: a feature slice that uses another one, directly and through the route table. */
export {PendingBooking} from "../reservation/pending-booking";
export const planted = Object.keys(routes);
