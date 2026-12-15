package com.olusegunlight.wallet.kyc.service;

import com.olusegunlight.wallet.audit.annotation.Audited;
import com.olusegunlight.wallet.kyc.entity.TierChangeRequest;
import com.olusegunlight.wallet.kyc.repository.TierChangeRequestRepository;
import com.olusegunlight.wallet.user.entity.KycTier;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import com.olusegunlight.wallet.user.service.UserNotFoundException;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class TierChangeService {

    private static final String ONE_PENDING_INDEX = "tier_change_requests_one_pending_key";

    private final TierChangeRequestRepository requests;
    private final UserAccountRepository users;
    private final Clock clock;

    public TierChangeService(TierChangeRequestRepository requests, UserAccountRepository users, Clock clock) {
        this.requests = requests;
        this.users = users;
        this.clock = clock;
    }

    @Audited(action = "TIER_CHANGE_REQUEST")
    @Transactional
    public TierChangeRequest request(UUID userId, KycTier tier, String maker) {
        if (!users.existsById(userId)) {
            throw new UserNotFoundException(userId);
        }
        try {
            return requests.saveAndFlush(new TierChangeRequest(userId, tier, maker, Instant.now(clock)));
        } catch (DataIntegrityViolationException ex) {
            if (ex.getCause() instanceof ConstraintViolationException cve
                    && ONE_PENDING_INDEX.equals(cve.getConstraintName())) {
                throw new RequestAlreadyPendingException();
            }
            throw ex;
        }
    }

    @Audited(action = "TIER_CHANGE_APPROVE")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public TierChangeRequest approve(UUID requestId, String checker) {
        TierChangeRequest request = requests.findById(requestId)
                .orElseThrow(() -> new TierRequestNotFoundException(requestId));
        request.approve(checker, Instant.now(clock));
        UserAccount user = users.findById(request.getUserId())
                .orElseThrow(() -> new UserNotFoundException(request.getUserId()));
        user.changeKycTier(request.getRequestedTier());
        return request;
    }

    @Audited(action = "TIER_CHANGE_REJECT")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public TierChangeRequest reject(UUID requestId, String checker) {
        TierChangeRequest request = requests.findById(requestId)
                .orElseThrow(() -> new TierRequestNotFoundException(requestId));
        request.reject(checker, Instant.now(clock));
        return request;
    }
}
