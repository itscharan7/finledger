package com.finledger.kafka.consumer;

import com.finledger.config.KafkaConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Listens for completed/reversed transaction events and sends a
 * (mocked in dev) email receipt. Decoupled from the transaction's own
 * request/response cycle via Kafka, so a slow email provider never adds
 * latency to the actual money-moving API call.
 */
@Component
public class TransactionEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(TransactionEventConsumer.class);

    private final JavaMailSender mailSender;

    public TransactionEventConsumer(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @KafkaListener(topics = KafkaConfig.TRANSACTION_EVENTS_TOPIC, groupId = "finledger-notification-group")
    public void onTransactionEvent(String payload) {
        log.info("Received transaction event: {}", payload);

        // In local/dev profile this points at a fake SMTP (e.g. MailHog/Mailtrap)
        // configured in application.yml - it never sends real email unless
        // real SMTP credentials are supplied in application-prod.yml.
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setTo("user@example.com"); // resolved from account owner in a fuller implementation
            message.setSubject("FinLedger Transaction Receipt");
            message.setText("Your transaction has been processed:\n\n" + payload);
            mailSender.send(message);
        } catch (Exception ex) {
            log.warn("Could not send notification email (expected if no SMTP configured locally): {}", ex.getMessage());
        }
    }
}
