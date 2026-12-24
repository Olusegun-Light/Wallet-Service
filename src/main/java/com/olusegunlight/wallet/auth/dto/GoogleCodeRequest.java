package com.olusegunlight.wallet.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record GoogleCodeRequest(@NotBlank String code) {
}
