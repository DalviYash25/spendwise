package com.spendwise.category;

import java.util.Objects;

import com.spendwise.common.BaseAuditableEntity;
import com.spendwise.common.TransactionType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Entity
@Table(name = "default_category_templates")
public class DefaultCategoryTemplate extends BaseAuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 60)
    @Column(name = "name", nullable = false, length = 60)
    private String name;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 16)
    private TransactionType type;

    @NotBlank
    @Size(max = 40)
    @Column(name = "icon", nullable = false, length = 40)
    private String icon = "tag";

    @NotBlank
    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$")
    @Column(name = "color_hex", nullable = false, length = 7, columnDefinition = "CHAR(7)")
    private String colorHex = "#64748B";

    @Min(0)
    @Column(name = "sort_order", nullable = false, columnDefinition = "SMALLINT UNSIGNED")
    private int sortOrder = 0;

    @Column(name = "is_active", nullable = false, columnDefinition = "TINYINT(1)")
    private boolean active = true;

    public DefaultCategoryTemplate() {
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public TransactionType getType() {
        return type;
    }

    public void setType(TransactionType type) {
        this.type = type;
    }

    public String getIcon() {
        return icon;
    }

    public void setIcon(String icon) {
        this.icon = icon;
    }

    public String getColorHex() {
        return colorHex;
    }

    public void setColorHex(String colorHex) {
        this.colorHex = colorHex;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        DefaultCategoryTemplate other = (DefaultCategoryTemplate) o;
        return id != null && Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

    @Override
    public String toString() {
        return "DefaultCategoryTemplate{id=" + id
            + ", name='" + name + '\''
            + ", type=" + type
            + ", sortOrder=" + sortOrder
            + ", active=" + active
            + '}';
    }
}
