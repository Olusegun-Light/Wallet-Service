package com.olusegunlight.wallet.limit.dto;

public record LimitsResponse(String tier, String single, String daily, String sentToday, String remainingToday) {
}
