package com.trinhminhvi.techshop.features.notification.service;

public interface EmailSender {
    void send(String to, String subject, String htmlBody);
}
