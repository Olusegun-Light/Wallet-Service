package com.olusegunlight.wallet.user.job;

import com.olusegunlight.wallet.user.service.RegistrationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class WalletProvisioningJob {

    private static final Logger log = LoggerFactory.getLogger(WalletProvisioningJob.class);

    private final RegistrationService registrationService;

    public WalletProvisioningJob(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @Scheduled(fixedDelayString = "${wallet.provisioning.wallet-check}")
    public void openMissingWallets() {
        int opened = registrationService.openMissingWallets();
        if (opened > 0) {
            log.info("Opened {} missing ledger wallets", opened);
        }
    }
}
