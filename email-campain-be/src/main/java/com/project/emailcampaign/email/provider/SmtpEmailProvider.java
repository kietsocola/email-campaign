package com.project.emailcampaign.email.provider;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "spring.mail.host")
public class SmtpEmailProvider implements EmailProvider {
    
    private final JavaMailSender mailSender;
    
    @Override
    public String send(EmailMessage message) throws Exception {
        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
            
            helper.setTo(message.getTo());
            helper.setSubject(message.getSubject());
            helper.setText(message.getHtmlBody(), true);
            
            if (message.getFrom() != null) {
                helper.setFrom(message.getFrom());
            }
            
            mailSender.send(mimeMessage);
            
            // Generate tracking ID (SMTP doesn't provide one)
            String messageId = UUID.randomUUID().toString();
            
            log.debug("Sent email via SMTP to: {}", message.getTo());
            
            return messageId;
            
        } catch (MessagingException e) {
            log.error("SMTP send failed", e);
            throw new Exception("Failed to send email via SMTP: " + e.getMessage(), e);
        }
    }
    
    @Override
    public String getProviderName() {
        return "SMTP";
    }
    
    @Override
    public boolean isHealthy() {
        try {
            mailSender.createMimeMessage();
            return true;
        } catch (Exception e) {
            log.error("SMTP health check failed", e);
            return false;
        }
    }
    
    @Override
    public int getRateLimitPerMinute() {
        return 100; // Gmail free tier limit
    }
}