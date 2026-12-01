package com.adinsights.domain;

import java.util.regex.Pattern;

/** Comes from the URL, so a bad value is the caller's fault and ends up as a 400. */
public record CampaignId(String value) {

    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    public CampaignId {
        if (value == null || !VALID.matcher(value).matches()) {
            throw new InvalidQueryException("campaignId must be 1-64 chars: letters, digits, '-' or '_'");
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
