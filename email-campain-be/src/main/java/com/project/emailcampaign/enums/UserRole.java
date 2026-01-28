package com.project.emailcampaign.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum UserRole {
    ADMIN("Admin", "Full system access"),
    MANAGER("Manager", "Create and manage campaigns"),
    VIEWER("Viewer", "Read-only access");

    private final String displayName;
    private final String description;

    public boolean isAdmin() {
        return this == ADMIN;
    }

    public boolean canCreateCampaigns() {
        return this == ADMIN || this == MANAGER;
    }

    public boolean isReadOnly() {
        return this == VIEWER;
    }
}