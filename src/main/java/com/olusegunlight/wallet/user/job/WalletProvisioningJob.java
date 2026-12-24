package com.olusegunlight.wallet.user.job;

import com.olusegunlight.wallet.common.lock.JobLock;
import com.olusegunlight.wallet.user.service.RegistrationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class WalletProvisioningJob {

    private static final Logger log = LoggerFactory.getLogger(WalletProvisioningJob.class);
    private static final String LOCK_NAME = "wallet-provisioning";
    private static final Duration MAX_RUN_TIME = Duration.ofMinutes(4);

    private final RegistrationService registrationService;
    private final JobLock jobLock;

    public WalletProvisioningJob(RegistrationService registrationService, JobLock jobLock) {
        this.registrationService = registrationService;
        this.jobLock = jobLock;
    }

    @Scheduled(fixedDelayString = "${wallet.provisioning.wallet-check}")
    public void openMissingWallets() {
        jobLock.runExclusively(LOCK_NAME, MAX_RUN_TIME, () -> {
            int opened = registrationService.openMissingWallets();
            if (opened > 0) {
                log.info("Opened {} missing ledger wallets", opened);
            }
        });
    }
}
