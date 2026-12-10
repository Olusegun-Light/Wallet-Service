package com.olusegunlight.wallet.admin.dto;

import com.olusegunlight.wallet.user.entity.Role;
import jakarta.validation.constraints.NotNull;

public record ChangeRoleRequest(@NotNull Role role) {
}
