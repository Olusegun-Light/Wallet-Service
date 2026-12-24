package com.olusegunlight.wallet.transfer.service;

import com.olusegunlight.wallet.audit.annotation.Audited;
import com.olusegunlight.wallet.balance.service.WalletNotFoundException;
import com.olusegunlight.wallet.common.ratelimit.FixedWindowRateLimiter;
import com.olusegunlight.wallet.ledger.client.LedgerGateway;
import com.olusegunlight.wallet.ledger.client.LedgerKeys;
import com.olusegunlight.wallet.ledger.client.LedgerRejectedException;
import com.olusegunlight.wallet.ledger.client.LedgerTransfer;
import com.olusegunlight.wallet.transfer.config.TransferRateProperties;
import com.olusegunlight.wallet.transfer.dto.SendMoneyRequest;
import com.olusegunlight.wallet.transfer.entity.Transfer;
import com.olusegunlight.wallet.transfer.entity.TransferStatus;
import com.olusegunlight.wallet.transfer.repository.TransferRepository;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
public class TransferService {

    private final UserAccountRepository users;
    private final TransferRepository transfers;
    private final TransferReservations reservations;
    private final LedgerGateway ledger;
    private final FixedWindowRateLimiter rateLimiter;
    private final TransferRateProperties rate;
    private final Clock clock;

    public TransferService(UserAccountRepository users, TransferRepository transfers,
                           TransferReservations reservations, LedgerGateway ledger,
                           FixedWindowRateLimiter rateLimiter, TransferRateProperties rate, Clock clock) {
        this.users = users;
        this.transfers = transfers;
        this.reservations = reservations;
        this.ledger = ledger;
        this.rateLimiter = rateLimiter;
        this.rate = rate;
        this.clock = clock;
    }

    private static final int MAX_KEY_LENGTH = 100;

    @Audited(action = "TRANSFER_SEND")
    public SendResult send(String senderEmail, String idempotencyKey, SendMoneyRequest request) {
        if (idempotencyKey.isBlank() || idempotencyKey.length() > MAX_KEY_LENGTH) {
            throw new InvalidIdempotencyKeyException();
        }
        UserAccount sender = users.findByEmail(senderEmail).orElseThrow(WalletNotFoundException::new);
        if (sender.getLedgerAccountId() == null) {
            throw new WalletNotFoundException();
        }
        if (!rateLimiter.tryAcquire("transfers:" + sender.getId(), rate.maxPerWindow(), rate.window())) {
            throw new TooManyTransfersException(rate.window().toSeconds());
        }
        UserAccount recipient = users.findByEmail(request.recipientEmail().strip().toLowerCase(Locale.ROOT))
                .filter(user -> user.getLedgerAccountId() != null)
                .orElseThrow(RecipientNotFoundException::new);
        if (recipient.getId().equals(sender.getId())) {
            throw new CannotSendToSelfException();
        }

        Reservation reservation = reservations.reserve(sender.getId(), recipient.getId(), request.amount(),
                idempotencyKey, Instant.now(clock));
        Transfer transfer = reservation.transfer();
        if (transfer.getStatus() == TransferStatus.COMPLETED) {
            return new SendResult(transfer, true);
        }
        if (transfer.getStatus() == TransferStatus.FAILED) {
            throw new LedgerRejectedException(transfer.getFailureCode());
        }

        try {
            LedgerTransfer entry = ledger.transfer(sender.getLedgerAccountId(), recipient.getLedgerAccountId(),
                    request.amount(), LedgerKeys.forTransfer(sender.getId(), idempotencyKey));
            return new SendResult(reservations.complete(transfer.getId(), entry.id()), reservation.seenBefore());
        } catch (LedgerRejectedException rejected) {
            reservations.fail(transfer.getId(), rejected.getCode());
            throw rejected;
        }
    }

    public List<Transfer> sentBy(String senderEmail) {
        return users.findByEmail(senderEmail)
                .map(sender -> transfers.findBySenderIdOrderByCreatedAtDesc(sender.getId()))
                .orElse(List.of());
    }
}
