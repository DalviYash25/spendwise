package com.spendwise.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.spendwise.security.ConditionalOnPersistence;

@Component
@ConditionalOnPersistence
public class DemoCleanupScheduler {

    private static final Logger log = LoggerFactory.getLogger(DemoCleanupScheduler.class);

    private final DemoService demoService;

    public DemoCleanupScheduler(DemoService demoService) {
        this.demoService = demoService;
    }

    @Scheduled(fixedDelayString = "${spendwise.demo.cleanup-interval-ms:300000}")
    public void runCleanup() {
        int removed = demoService.cleanupExpiredDemoAccounts();
        if (removed > 0) {
            log.info("Cleaned up {} expired demo account(s).", removed);
        }
    }
}
