package com.olusegunlight.wallet.transfer.service;

import com.olusegunlight.wallet.transfer.entity.Transfer;

public record SendResult(Transfer transfer, boolean replayed) {
}
