package com.project.emailcampaign.repository;

import com.project.emailcampaign.entity.Recipient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public interface RecipientRepository extends JpaRepository<Recipient, Long> {

    Optional<Recipient> findByEmail(String email);

    Boolean existsByEmail(String email);

    // Bulk operations for performance
    @Query("SELECT r.email FROM Recipient r WHERE r.email IN :emails")
    Set<String> findExistingEmails(@Param("emails") Collection<String> emails);

    List<Recipient> findByEmailIn(Collection<String> emails);

    // Search by email or name
    @Query("SELECT r FROM Recipient r WHERE " +
           "LOWER(r.email) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(r.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))")
    Page<Recipient> search(@Param("keyword") String keyword, Pageable pageable);

    // Count active recipients
    Long countByIsActiveTrue();
}