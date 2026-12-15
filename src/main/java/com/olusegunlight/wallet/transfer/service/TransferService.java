package com.olusegunlight.wallet.transfer.service;

import com.olusegunlight.wallet.audit.annotation.Audited;
import com.olusegunlight.wallet.balance.service.WalletNotFoundException;
import com.olusegunlight.wallet.ledger.client.LedgerGateway;
import com.olusegunlight.wallet.ledger.client.LedgerTransfer;
import com.olusegunlight.wallet.limit.rule.TransferAttempt;
import com.olusegunlight.wallet.limit.rule.TransferRule;
import com.olusegunlight.wallet.transfer.dto.SendMoneyRequest;
import com.olusegunlight.wallet.transfer.entity.Transfer;
import com.olusegunlight.wallet.transfer.repository.TransferRepository;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class TransferService {

    private final UserAccountRepository users;
    private final TransferRepository transfers;
    private final LedgerGateway ledger;
    private final List<TransferRule> rules;
    private final Clock clock;

    public TransferService(
            UserAccountRepository users, TransferRepository transfers, LedgerGateway ledger,
            List<TransferRule> rules, Clock clock) {
        this.users = users;
        this.transfers = transfers;
        this.ledger = ledger;
        this.rules = rules;
        this.clock = clock;
    }

    @Audited(action = "TRANSFER_SEND")
    public SendResult send(String senderEmail, String idempotencyKey, SendMoneyRequest request) {
        UserAccount sender = users.findByEmail(senderEmail).orElseThrow(WalletNotFoundException::new);
        if (sender.getLedgerAccountId() == null) {
            throw new WalletNotFoundException();
        }
        UserAccount recipient = users.findByEmail(request.recipientEmail().strip().toLowerCase(Locale.ROOT))
                .filter(user -> user.getLedgerAccountId() != null)
                .orElseThrow(RecipientNotFoundException::new);
        if (recipient.getId().equals(sender.getId())) {
            throw new CannotSendToSelfException();
        }

        Optional<Transfer> earlier = transfers.findBySenderIdAndIdempotencyKey(sender.getId(), idempotencyKey);
        if (earlier.isPresent()) {
            return replay(earlier.get(), recipient, request);
        }

        Instant now = clock.instant();
        TransferAttempt attempt = new TransferAttempt(sender.getId(), sender.getKycTier(), request.amount(), now);
        rules.forEach(rule -> rule.check(attempt));

        LedgerTransfer entry = ledger.transfer(sender.getLedgerAccountId(), recipient.getLedgerAccountId(),
                request.amount(), sender.getId() + ":" + idempotencyKey);
        Transfer transfer = new Transfer(sender.getId(), recipient.getId(), request.amount(), idempotencyKey, entry.id(), now);
        try {
            return new SendResult(transfers.saveAndFlush(transfer), false);
        } catch (DataIntegrityViolationException raceLost) {
            Transfer winner = transfers.findBySenderIdAndIdempotencyKey(sender.getId(), idempotencyKey).orElseThrow();
            return replay(winner, recipient, request);
        }
    }

    public List<Transfer> sentBy(String senderEmail) {
        return users.findByEmail(senderEmail)
                .map(sender -> transfers.findBySenderIdOrderByCreatedAtDesc(sender.getId()))
                .orElse(List.of());
    }

    private static SendResult replay(Transfer earlier, UserAccount recipient, SendMoneyRequest request) {
        if (!earlier.sameRequestAs(recipient.getId(), request.amount())) {
            throw new IdempotencyKeyReusedException();
        }
        return new SendResult(earlier, true);
    }
}
