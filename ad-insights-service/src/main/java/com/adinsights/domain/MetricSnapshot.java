package com.adinsights.domain;

/**
 * uniqueCustomers = distinct visitors, totalEvents = raw event count.
 * The case study says "number of customers", so uniqueCustomers is the main number.
 */
public record MetricSnapshot(long uniqueCustomers, long totalEvents) {

    public static final MetricSnapshot EMPTY = new MetricSnapshot(0, 0);
}
