package com.corplearning.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(EmailDeliveryService.class);

    private final JavaMailSender mailSender;

    @Value("${corp-learning.smtp.enabled:false}")
    private boolean smtpEnabled;

    @Value("${corp-learning.smtp.from:noreply@corplearning.local}")
    private String fromAddress;

    public EmailDeliveryService(org.springframework.beans.factory.ObjectProvider<JavaMailSender> mailSender) {
        this.mailSender = mailSender.getIfAvailable();
    }

    public void send(String to, String subject, String body) {
        if (smtpEnabled && mailSender != null) {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(fromAddress);
            msg.setTo(to);
            msg.setSubject(subject);
            msg.setText(body);
            mailSender.send(msg);
        } else {
            log.info("EMAIL_STUB to={} subject={} body={}", to, subject, body);
        }
    }
}
