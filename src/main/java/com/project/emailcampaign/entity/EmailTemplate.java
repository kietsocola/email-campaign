package com.project.emailcampaign.entity;

import io.hypersistence.utils.hibernate.type.array.ListArrayType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Type;

import com.project.emailcampaign.entity.base.SoftDeletableEntity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Entity
@Table(
    name = "email_templates",
    indexes = {
        @Index(name = "idx_templates_name", columnList = "name"),
    }
)
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"htmlBody", "createdBy", "updatedBy"})
public class EmailTemplate extends SoftDeletableEntity {

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "subject", nullable = false, length = 500)
    private String subject;

    @Column(name = "html_body", nullable = false, columnDefinition = "TEXT")
    private String htmlBody;

    @Column(name = "plain_text_body", columnDefinition = "TEXT")
    private String plainTextBody;

    // PostgreSQL array for variables
    @Type(ListArrayType.class)
    @Column(name = "variables", columnDefinition = "varchar(100)[]")
    @Builder.Default
    private List<String> variables = new ArrayList<>();

    @Column(name = "category", length = 100)
    private String category;

    @Type(ListArrayType.class)
    @Column(name = "tags", columnDefinition = "varchar(100)[]")
    @Builder.Default
    private List<String> tags = new ArrayList<>();

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "version", nullable = false)
    @Builder.Default
    private Integer version = 1;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_template_id")
    private EmailTemplate parentTemplate;

    @Column(name = "usage_count", nullable = false)
    @Builder.Default
    private Integer usageCount = 0;

    @Column(name = "last_used_at")
    private LocalDateTime lastUsedAt;

    @Transient
    public List<String> extractVariables() {
        List<String> extractedVars = new ArrayList<>();
        Pattern pattern = Pattern.compile("\\{\\{\\s*(\\w+)\\s*\\}\\}");
        
        // Extract from subject
        Matcher subjectMatcher = pattern.matcher(this.subject);
        while (subjectMatcher.find()) {
            String var = subjectMatcher.group(1);
            if (!extractedVars.contains(var)) {
                extractedVars.add(var);
            }
        }
        
        // Extract from HTML body
        Matcher bodyMatcher = pattern.matcher(this.htmlBody);
        while (bodyMatcher.find()) {
            String var = bodyMatcher.group(1);
            if (!extractedVars.contains(var)) {
                extractedVars.add(var);
            }
        }
        
        return extractedVars;
    }

    @Transient
    public String renderSubject(Map<String, Object> variables) {
        return renderTemplate(this.subject, variables);
    }

    @Transient
    public String renderHtmlBody(Map<String, Object> variables) {
        return renderTemplate(this.htmlBody, variables);
    }

    private String renderTemplate(String template, Map<String, Object> variables) {
        String result = template;
        
        for (Map.Entry<String, Object> entry : variables.entrySet()) {
            String placeholder = "{{" + entry.getKey() + "}}";
            String value = entry.getValue() != null ? entry.getValue().toString() : "";
            result = result.replace(placeholder, value);
        }
        
        return result;
    }

    @Transient
    public void incrementUsage() {
        this.usageCount++;
        this.lastUsedAt = LocalDateTime.now();
    }

    @Transient
    public EmailTemplate cloneTemplate(String newName) {
        return EmailTemplate.builder()
            .name(newName)
            .description(this.description)
            .subject(this.subject)
            .htmlBody(this.htmlBody)
            .plainTextBody(this.plainTextBody)
            .variables(new ArrayList<>(this.variables))
            .category(this.category)
            .tags(new ArrayList<>(this.tags))
            .isActive(true)
            .version(1)
            .parentTemplate(this)
            .build();
    }
}