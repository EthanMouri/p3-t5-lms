/** Supplies a testable UTC clock and activates managed assessment-expiry jobs. */
package com.rev.lms_backend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

@Configuration
@EnableScheduling
public class AssessmentSchedulingConfiguration {
    /** Server time determines availability and deadlines; tests can supply a fixed Clock. */
    @Bean
    public Clock assessmentClock() {
        return Clock.systemUTC();
    }
}
