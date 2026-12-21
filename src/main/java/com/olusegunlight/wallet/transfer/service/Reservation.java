package com.olusegunlight.wallet.transfer.service;

import com.olusegunlight.wallet.transfer.entity.Transfer;

public record Reservation(Transfer transfer, Boolean seenBefore) {
}
