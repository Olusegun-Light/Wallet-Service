package com.olusegunlight.wallet.outbox.service;

import java.util.UUID;

public interface OutboxHandler {

    String type();

    void handle(UUID aggregateID);
}
