package com.morality.backend.character;

import com.morality.backend.experience.Experience;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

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

    protected Character() {
    }

    public Character(Experience experience, String name, String description) {
        this.experience = experience;
        updateDetails(name, description);
    }

    public void updateDetails(String name, String description) {
        this.name = name;
        this.description = description;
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
}
