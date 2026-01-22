package com.project.emailcampaign.repository;

import com.project.emailcampaign.entity.EmailTemplate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface EmailTemplateRepository extends JpaRepository<EmailTemplate, Long> {
    
    Optional<EmailTemplate> findByName(String name);
    
    Page<EmailTemplate> findByIsActiveTrue(Pageable pageable);
    
    Page<EmailTemplate> findByCategory(String category, Pageable pageable);
    
    // Search by name or description
    @Query("SELECT t FROM EmailTemplate t WHERE " +
           "LOWER(t.name) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(t.description) LIKE LOWER(CONCAT('%', :keyword, '%'))")
    Page<EmailTemplate> search(@Param("keyword") String keyword, Pageable pageable);
}