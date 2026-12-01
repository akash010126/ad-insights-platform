package com.adinsights.domain;

public enum Metric {
    IMPRESSIONS("impressions"),
    CLICKS("clicks"),
    CLICK_TO_BASKET("clickToBasket");

    private final String apiName;

    Metric(String apiName) {
        this.apiName = apiName;
    }

    public String apiName() {
        return apiName;
    }
}
