package com.pm.authservice.service;

import com.pm.authservice.repository.UserSessionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

/** Deletes sessions a day after they end, so the tables don't keep growing. */
@Component
public class SessionCleanup {

    private static final Logger log = LoggerFactory.getLogger(SessionCleanup.class);

    private final UserSessionRepository sessions;

    public SessionCleanup(UserSessionRepository sessions) {
        this.sessions = sessions;
    }

    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT1M")
    @Transactional
    public void deleteEndedSessions() {
        int deleted = sessions.deleteEndedBefore(Instant.now().minus(Duration.ofDays(1)));
        if (deleted > 0) {
            log.info("Deleted {} ended sessions", deleted);
        }
    }
}
