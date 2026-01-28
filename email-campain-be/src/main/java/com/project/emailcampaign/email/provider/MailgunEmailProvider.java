package com.project.emailcampaign.email.provider;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.email.mailgun.api-key")
public class MailgunEmailProvider implements EmailProvider {
    
    private final RestTemplate restTemplate = new RestTemplate();
    
    // TODO: Inject from configuration
    private static final String API_KEY = "your-mailgun-api-key";
    private static final String DOMAIN = "your-domain.mailgun.org";
    private static final String BASE_URL = "https://api.mailgun.net/v3";
    
    @Override
    public String send(EmailMessage message) throws Exception {
        try {
            String url = String.format("%s/%s/messages", BASE_URL, DOMAIN);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
            headers.setBasicAuth("api", API_KEY);
            
            MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
            body.add("from", message.getFrom() != null ? message.getFrom() : "noreply@" + DOMAIN);
            body.add("to", message.getTo());
            body.add("subject", message.getSubject());
            body.add("html", message.getHtmlBody());
            
            HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(body, headers);
            
            ResponseEntity<MailgunResponse> response = restTemplate.postForEntity(
                url, request, MailgunResponse.class
            );
            
            if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                log.debug("Sent email via Mailgun to: {}", message.getTo());
                return response.getBody().getId();
            } else {
                throw new Exception("Mailgun API returned non-200 status");
            }
            
        } catch (Exception e) {
            log.error("Mailgun send failed", e);
            throw new Exception("Failed to send email via Mailgun: " + e.getMessage(), e);
        }
    }
    
    @Override
    public String getProviderName() {
        return "MAILGUN";
    }
    
    @Override
    public boolean isHealthy() {
        try {
            String url = String.format("%s/%s", BASE_URL, DOMAIN);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setBasicAuth("api", API_KEY);
            
            HttpEntity<String> request = new HttpEntity<>(headers);
            
            ResponseEntity<String> response = restTemplate.exchange(
                url, HttpMethod.GET, request, String.class
            );
            
            return response.getStatusCode() == HttpStatus.OK;
        } catch (Exception e) {
            log.error("Mailgun health check failed", e);
            return false;
        }
    }
    
    @Override
    public int getRateLimitPerMinute() {
        return 1000; // Mailgun default
    }
    
    // Response DTO
    private static class MailgunResponse {
        private String id;
        private String message;
        
        public String getId() {
            return id;
        }
        
        public void setId(String id) {
            this.id = id;
        }
        
        public String getMessage() {
            return message;
        }
        
        public void setMessage(String message) {
            this.message = message;
        }
    }
}