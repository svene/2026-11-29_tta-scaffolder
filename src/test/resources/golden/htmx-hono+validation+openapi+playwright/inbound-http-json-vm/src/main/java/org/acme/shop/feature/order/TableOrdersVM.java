package org.acme.shop.feature.order;

/** View model of the TableOrders route: one table's order form and its orders, side by side in its row. */
public record TableOrdersVM(int table, OrderFormVM form, TableOrderListVM list) {
}
