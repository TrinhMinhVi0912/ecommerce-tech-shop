package com.trinhminhvi.techshop.features.notification.service;

import com.trinhminhvi.techshop.features.notification.entity.EmailOutbox;
import com.trinhminhvi.techshop.features.notification.enums.EmailTemplateType;

public interface EmailOutboxService {

    EmailOutbox enqueue(String eventKey, String recipient, String subject, String htmlBody, EmailTemplateType templateType);

    void tryDispatch(EmailOutbox outbox);

    int processPendingBatch();
}
