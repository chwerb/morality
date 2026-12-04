package com.morality.backend.storygraph;

import com.morality.backend.experience.Experience;
import com.morality.backend.story.Scene;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.util.UUID;

/** Separate authoring configuration keeps Experience metadata independent of the graph model. */
@Entity
@Table(name = "story_configurations")
public class StoryConfiguration {
    @Id
    private UUID experienceId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "experience_id", nullable = false, updatable = false)
    private Experience experience;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "start_scene_id")
    private Scene startScene;

    protected StoryConfiguration() {
    }

    public StoryConfiguration(Experience experience, Scene startScene) {
        this.experience = experience;
        this.startScene = startScene;
    }

    public UUID getExperienceId() {
        return experienceId;
    }

    public Scene getStartScene() {
        return startScene;
    }

    public void setStartScene(Scene startScene) {
        this.startScene = startScene;
    }
}
