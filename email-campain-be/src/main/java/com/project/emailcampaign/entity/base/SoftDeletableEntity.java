package com.project.emailcampaign.entity.base;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDateTime;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@MappedSuperclass
@SQLDelete(sql = "UPDATE {table} SET deleted_at = NOW() WHERE id = ?")
@SQLRestriction("deleted_at IS NULL")
public abstract class SoftDeletableEntity extends AuditableEntity {

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Transient
    public void softDelete() {
        this.deletedAt = LocalDateTime.now();
    }

    @Transient
    public void restore() {
        this.deletedAt = null;
    }

    @Transient
    public boolean isDeleted() {
        return this.deletedAt != null;
    }
}