package com.olusegunlight.wallet.transfer.service;

import com.olusegunlight.wallet.limit.rule.TransferAttempt;
import com.olusegunlight.wallet.limit.rule.TransferRule;
import com.olusegunlight.wallet.transfer.entity.Transfer;
import com.olusegunlight.wallet.transfer.repository.TransferRepository;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class TransferReservations {

    private final UserAccountRepository users;
    private final TransferRepository transfers;
    private final List<TransferRule> rules;

    public TransferReservations(UserAccountRepository users, TransferRepository transfers, List<TransferRule> rules) {
        this.users = users;
        this.transfers = transfers;
        this.rules = rules;
    }

    @Transactional
    public Reservation reserve(UUID senderId, UUID recipientId, BigDecimal amount, String idempotencyKey,
                               Instant now) {
        UserAccount sender = users.findByIdForUpdate(senderId).orElseThrow();

        Optional<Transfer> earlier = transfers.findBySenderIdAndIdempotencyKey(senderId, idempotencyKey);
        if (earlier.isPresent()) {
            if (!earlier.get().sameRequestAs(recipientId, amount)) {
                throw new IdempotencyKeyReusedException();
            }
            return new Reservation(earlier.get(), true);
        }

        TransferAttempt attempt = new TransferAttempt(senderId, sender.getKycTier(), amount, now);
        rules.forEach(rule -> rule.check(attempt));
        return new Reservation(transfers.save(new Transfer(senderId, recipientId, amount, idempotencyKey, now)), false);
    }

    @Transactional
    public Transfer complete(UUID transferId, String ledgerEntryId) {
        Transfer transfer = transfers.findById(transferId).orElseThrow();
        transfer.complete(ledgerEntryId);
        return transfer;
    }

    @Transactional
    public void fail(UUID transferId, String failureCode) {
        transfers.findById(transferId).orElseThrow().fail(failureCode);
    }
}
