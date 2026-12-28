package com.gastos.category;

import com.gastos.shared.EntryType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "category")
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 60)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EntryType type;

    @Column(nullable = false)
    private boolean archived;

    protected Category() {
        // exigido pelo JPA
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public EntryType getType() {
        return type;
    }

    public boolean isArchived() {
        return archived;
    }
}
