package com.finledger.outbox;

import com.finledger.config.KafkaConfig;
import com.finledger.domain.entity.OutboxEvent;
import com.finledger.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * Polls outbox_events for unpublished rows and pushes them to Kafka, then
 * marks them published. This is what makes event delivery reliable: the
 * event row was written in the SAME database transaction as the ledger
 * entries (see TransactionExecutor), so if the app crashes at any point,
 * either both the ledger write AND the outbox row exist, or neither does -
 * there's no window where money moved but no event was ever recorded to
 * eventually publish.
 *
 * Runs every 2 seconds. In a multi-instance deployment, multiple pollers
 * running this concurrently is safe-ish for this project's scope (Kafka
 * consumers should be idempotent) - a production system would add a
 * SELECT ... FOR UPDATE SKIP LOCKED to fully prevent double-publish.
 */
@Component
@RequiredArgsConstructor
public class OutboxEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxEventPublisher.class);

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    @Scheduled(fixedDelay = 2000)
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> pending = outboxEventRepository.findTop50ByPublishedFalseOrderByCreatedAtAsc();
        if (pending.isEmpty()) {
            return;
        }

        for (OutboxEvent event : pending) {
            try {
                String topic = switch (event.getEventType()) {
                    case "transaction.completed", "transaction.reversed" -> KafkaConfig.TRANSACTION_EVENTS_TOPIC;
                    default -> KafkaConfig.NOTIFICATION_EVENTS_TOPIC;
                };
                kafkaTemplate.send(topic, String.valueOf(event.getAggregateId()), event.getPayload());

                event.setPublished(true);
                event.setPublishedAt(Instant.now());
                outboxEventRepository.save(event);
            } catch (Exception ex) {
                // Leave unpublished - will be retried on the next poll cycle.
                log.error("Failed to publish outbox event id={}: {}", event.getId(), ex.getMessage());
            }
        }
        log.debug("Published {} outbox events", pending.size());
    }
}
