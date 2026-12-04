package com.morality.backend.character;

import com.morality.backend.experience.Experience;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.ColumnDefault;

import java.util.UUID;

@Entity
@Table(name = "characters")
public class Character {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "experience_id", nullable = false, updatable = false)
    private Experience experience;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(length = 10000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @ColumnDefault("'SUPPORTING'")
    private CharacterRole role = CharacterRole.SUPPORTING;

    protected Character() {
    }

    public Character(Experience experience, String name, String description) {
        this(experience, name, description, CharacterRole.SUPPORTING);
    }

    public Character(Experience experience, String name, String description, CharacterRole role) {
        this.experience = experience;
        updateDetails(name, description, role);
    }

    public void updateDetails(String name, String description) {
        updateDetails(name, description, null);
    }

    public void updateDetails(String name, String description, CharacterRole role) {
        this.name = name;
        this.description = description;
        // Old API clients omit role; do not erase an already selected narrative role.
        if (role != null) {
            this.role = role;
        }
    }

    public UUID getId() {
        return id;
    }

    public Experience getExperience() {
        return experience;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public CharacterRole getRole() {
        return role;
    }
}
