package com.project.emailcampaign.repository;

import com.project.emailcampaign.entity.EmailProvider;
import com.project.emailcampaign.enums.ProviderType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EmailProviderRepository extends JpaRepository<EmailProvider, Long> {
    
    Optional<EmailProvider> findByName(String name);
    
    Optional<EmailProvider> findByIsDefaultTrue();
    
    List<EmailProvider> findByIsActiveTrue();
    
    List<EmailProvider> findByType(ProviderType type);
    
    // Find active providers ordered by priority
    @Query("SELECT p FROM EmailProvider p WHERE p.isActive = true ORDER BY p.priority ASC")
    List<EmailProvider> findActiveProvidersOrderedByPriority();
}