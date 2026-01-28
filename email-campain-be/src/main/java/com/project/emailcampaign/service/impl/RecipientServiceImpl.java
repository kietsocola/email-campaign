package com.project.emailcampaign.service.impl;

import com.project.emailcampaign.dto.mapper.RecipientMapper;
import com.project.emailcampaign.dto.request.CreateRecipientRequest;
import com.project.emailcampaign.dto.request.UpdateRecipientRequest;
import com.project.emailcampaign.dto.response.ImportResultResponse;
import com.project.emailcampaign.dto.response.PageResponse;
import com.project.emailcampaign.dto.response.RecipientResponse;
import com.project.emailcampaign.exception.BadRequestException;
import com.project.emailcampaign.exception.DuplicateResourceException;
import com.project.emailcampaign.exception.ResourceNotFoundException;
import com.project.emailcampaign.entity.Recipient;
import com.project.emailcampaign.entity.User;
import com.project.emailcampaign.repository.RecipientRepository;
import com.project.emailcampaign.repository.UserRepository;
import com.project.emailcampaign.service.RecipientService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecipientServiceImpl implements RecipientService {

    private final RecipientRepository recipientRepository;
    private final UserRepository userRepository;
    private final RecipientMapper recipientMapper;

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    @Override
    @Transactional
    public RecipientResponse createRecipient(CreateRecipientRequest request, Long userId) {
        log.info("Creating recipient with email: {}", request.getEmail());

        // Validate email format
        if (!isValidEmail(request.getEmail())) {
            throw new BadRequestException("Invalid email format: " + request.getEmail());
        }

        // Check if email already exists
        if (recipientRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateResourceException("Recipient with email already exists: " + request.getEmail());
        }

        // Get user
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        // Create recipient
        Recipient recipient = recipientMapper.toEntity(request);
        recipient.setCreatedBy(user);

        Recipient savedRecipient = recipientRepository.save(recipient);

        log.info("Recipient created successfully with ID: {}", savedRecipient.getId());
        return recipientMapper.toResponse(savedRecipient);
    }

    @Override
    @Transactional(readOnly = true)
    public RecipientResponse getRecipientById(Long id) {
        log.debug("Fetching recipient by ID: {}", id);

        Recipient recipient = recipientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recipient", "id", id));

        return recipientMapper.toResponse(recipient);
    }

    @Override
    @Transactional(readOnly = true)
    public RecipientResponse getRecipientByEmail(String email) {
        log.debug("Fetching recipient by email: {}", email);

        Recipient recipient = recipientRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Recipient", "email", email));

        return recipientMapper.toResponse(recipient);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<RecipientResponse> getAllRecipients(Pageable pageable) {
        log.debug("Fetching all recipients with pagination: {}", pageable);

        Page<Recipient> recipientPage = recipientRepository.findAll(pageable);

        return buildPageResponse(recipientPage);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<RecipientResponse> searchRecipients(String keyword, Pageable pageable) {
        log.debug("Searching recipients with keyword: {}", keyword);

        Page<Recipient> recipientPage = recipientRepository.search(keyword, pageable);

        return buildPageResponse(recipientPage);
    }

    @Override
    @Transactional
    public RecipientResponse updateRecipient(Long id, UpdateRecipientRequest request) {
        log.info("Updating recipient with ID: {}", id);

        Recipient recipient = recipientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recipient", "id", id));

        recipientMapper.updateEntity(recipient, request);

        Recipient updatedRecipient = recipientRepository.save(recipient);

        log.info("Recipient updated successfully: {}", id);
        return recipientMapper.toResponse(updatedRecipient);
    }

    @Override
    @Transactional
    public void deleteRecipient(Long id) {
        log.info("Deleting recipient with ID: {}", id);

        Recipient recipient = recipientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recipient", "id", id));

        // Soft delete
        recipient.softDelete();
        recipientRepository.save(recipient);

        log.info("Recipient soft-deleted successfully: {}", id);
    }

    @Override
    @Transactional
    public ImportResultResponse importFromCsv(MultipartFile file, List<String> defaultTags, Long userId) {
        log.info("Importing recipients from CSV file: {}", file.getOriginalFilename());

        if (file.isEmpty()) {
            throw new BadRequestException("File is empty");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        int totalRows = 0;
        int successCount = 0;
        int duplicateCount = 0;
        int errorCount = 0;
        List<Map<String, String>> errors = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8));
                CSVParser csvParser = CSVParser.parse(
                        reader,
                        CSVFormat.DEFAULT
                                .builder()
                                .setHeader()
                                .setSkipHeaderRecord(true)
                                .setIgnoreHeaderCase(true)
                                .setTrim(true)
                                .get())) {

            for (CSVRecord record : csvParser) {
                totalRows++;

                try {
                    String email = record.get("email");
                    String fullName = record.isMapped("name") ? record.get("name") : null;
                    String phone = record.isMapped("phone") ? record.get("phone") : null;
                    String company = record.isMapped("company") ? record.get("company") : null;

                    // Validate email
                    if (!isValidEmail(email)) {
                        errorCount++;
                        errors.add(Map.of(
                                "row", String.valueOf(totalRows),
                                "email", email,
                                "error", "Invalid email format"));
                        continue;
                    }

                    // Check duplicate
                    if (recipientRepository.existsByEmail(email)) {
                        duplicateCount++;
                        continue;
                    }

                    // Create recipient
                    Recipient recipient = Recipient.builder()
                            .email(email)
                            .fullName(fullName)
                            .phone(phone)
                            .company(company)
                            .tags(defaultTags != null ? new ArrayList<>(defaultTags) : new ArrayList<>())
                            .createdBy(user)
                            .build();

                    recipientRepository.save(recipient);
                    successCount++;

                } catch (Exception e) {
                    errorCount++;
                    errors.add(Map.of(
                            "row", String.valueOf(totalRows),
                            "error", e.getMessage()));
                }
            }

        } catch (Exception e) {
            log.error("Error importing CSV", e);
            throw new BadRequestException("Error processing CSV file: " + e.getMessage());
        }

        log.info("CSV import completed. Total: {}, Success: {}, Duplicate: {}, Error: {}",
                totalRows, successCount, duplicateCount, errorCount);

        return ImportResultResponse.builder()
                .totalRows(totalRows)
                .successCount(successCount)
                .duplicateCount(duplicateCount)
                .errorCount(errorCount)
                .errors(errors)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportToCsv(List<Long> recipientIds) {
        log.info("Exporting recipients to CSV. Count: {}", recipientIds.size());

        List<Recipient> recipients;

        if (recipientIds == null || recipientIds.isEmpty()) {
            recipients = recipientRepository.findAll();
        } else {
            recipients = recipientRepository.findAllById(recipientIds);
        }

        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
                OutputStreamWriter writer = new OutputStreamWriter(out, StandardCharsets.UTF_8);
                CSVPrinter csvPrinter = new CSVPrinter(
                        writer,
                        CSVFormat.DEFAULT
                                .builder()
                                .setHeader("email", "name", "phone", "company", "tags", "is_active")
                                .get())) {

            for (Recipient recipient : recipients) {
                csvPrinter.printRecord(
                        recipient.getEmail(),
                        recipient.getFullName(),
                        recipient.getPhone(),
                        recipient.getCompany(),
                        recipient.getTags() != null ? String.join(";", recipient.getTags()) : "",
                        recipient.getIsActive());
            }

            csvPrinter.flush();
            return out.toByteArray();

        } catch (Exception e) {
            log.error("Error exporting CSV", e);
            throw new BadRequestException("Error generating CSV file: " + e.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Long countActiveRecipients() {
        return recipientRepository.countByIsActiveTrue();
    }

    // Helper methods

    private boolean isValidEmail(String email) {
        return email != null && EMAIL_PATTERN.matcher(email).matches();
    }

    private PageResponse<RecipientResponse> buildPageResponse(Page<Recipient> recipientPage) {
        List<RecipientResponse> recipients = recipientPage.getContent().stream()
                .map(recipientMapper::toResponse)
                .collect(Collectors.toList());

        return PageResponse.<RecipientResponse>builder()
                .content(recipients)
                .pageNumber(recipientPage.getNumber())
                .pageSize(recipientPage.getSize())
                .totalElements(recipientPage.getTotalElements())
                .totalPages(recipientPage.getTotalPages())
                .isFirst(recipientPage.isFirst())
                .isLast(recipientPage.isLast())
                .build();
    }
}