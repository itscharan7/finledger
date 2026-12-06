package com.finledger.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling // powers the OutboxEventPublisher poller and ReconciliationJob
public class SchedulerConfig {
}
