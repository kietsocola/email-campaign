package com.project.emailcampaign.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ImportResultResponse {
    private Integer totalRows;
    private Integer successCount;
    private Integer duplicateCount;
    private Integer errorCount;
    private List<Map<String, String>> errors; // [{row: 5, email: "invalid@", error: "Invalid format"}]
}