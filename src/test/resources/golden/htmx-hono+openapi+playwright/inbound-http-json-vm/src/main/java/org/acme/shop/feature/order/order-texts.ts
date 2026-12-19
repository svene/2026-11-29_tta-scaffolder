/** The status of an order in words: `sent` is on its way to the kitchen, `in_kitchen` has arrived there. */
export const statusText = (status: string): string => status === "sent" ? "sent" : "in the kitchen";
