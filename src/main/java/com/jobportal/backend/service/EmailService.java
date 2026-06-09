package com.jobportal.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {
    private static final Logger logger = LoggerFactory.getLogger(EmailService.class);

    @Autowired(required = false)
    private JavaMailSender mailSender;

    public void sendEmail(String to, String subject, String text) {
        logger.info("=========================================");
        logger.info("SIMULATED EMAIL NOTIFICATION:");
        logger.info("To: {}", to);
        logger.info("Subject: {}", subject);
        logger.info("Content:\n{}", text);
        logger.info("=========================================");

        if (mailSender == null) {
            logger.warn("JavaMailSender is not configured. Email not sent via SMTP.");
            return;
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom("no-reply@jobportal.com");
            message.setTo(to);
            message.setSubject(subject);
            message.setText(text);
            mailSender.send(message);
            logger.info("Email sent successfully via SMTP server.");
        } catch (Exception e) {
            logger.warn("SMTP send failed (this is expected for mock/local setup): {}", e.getMessage());
        }
    }
}
