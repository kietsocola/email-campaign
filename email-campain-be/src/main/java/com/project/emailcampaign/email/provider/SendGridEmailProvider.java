package com.project.emailcampaign.email.provider;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.email.sendgrid.api-key")
public class SendGridEmailProvider implements EmailProvider {
    
    private final RestTemplate restTemplate = new RestTemplate();
    
    // TODO: Inject from configuration
    private static final String API_KEY = "your-sendgrid-api-key";
    private static final String BASE_URL = "https://api.sendgrid.com/v3";
    
    @Override
    public String send(EmailMessage message) throws Exception {
        try {
            String url = BASE_URL + "/mail/send";
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(API_KEY);
            
            Map<String, Object> body = buildSendGridPayload(message);
            
            HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);
            
            ResponseEntity<String> response = restTemplate.postForEntity(
                url, request, String.class
            );
            
            if (response.getStatusCode().is2xxSuccessful()) {
                // SendGrid returns message ID in X-Message-Id header
                String messageId = response.getHeaders().getFirst("X-Message-Id");
                log.debug("Sent email via SendGrid to: {}", message.getTo());
                return messageId != null ? messageId : "SUCCESS";
            } else {
                throw new Exception("SendGrid API returned non-2xx status");
            }
            
        } catch (Exception e) {
            log.error("SendGrid send failed", e);
            throw new Exception("Failed to send email via SendGrid: " + e.getMessage(), e);
        }
    }
    
    private Map<String, Object> buildSendGridPayload(EmailMessage message) {
        Map<String, Object> payload = new HashMap<>();
        
        // Personalizations
        Map<String, Object> personalization = new HashMap<>();
        personalization.put("to", List.of(Map.of("email", message.getTo())));
        payload.put("personalizations", List.of(personalization));
        
        // From
        String fromEmail = message.getFrom() != null ? message.getFrom() : "noreply@example.com";
        payload.put("from", Map.of("email", fromEmail));
        
        // Subject
        payload.put("subject", message.getSubject());
        
        // Content
        Map<String, String> content = new HashMap<>();
        content.put("type", "text/html");
        content.put("value", message.getHtmlBody());
        payload.put("content", List.of(content));
        
        return payload;
    }
    
    @Override
    public String getProviderName() {
        return "SENDGRID";
    }
    
    @Override
    public boolean isHealthy() {
        try {
            String url = BASE_URL + "/user/profile";
            
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(API_KEY);
            
            HttpEntity<String> request = new HttpEntity<>(headers);
            
            ResponseEntity<String> response = restTemplate.exchange(
                url, HttpMethod.GET, request, String.class
            );
            
            return response.getStatusCode() == HttpStatus.OK;
        } catch (Exception e) {
            log.error("SendGrid health check failed", e);
            return false;
        }
    }
    
    @Override
    public int getRateLimitPerMinute() {
        return 1000; // SendGrid default
    }
}