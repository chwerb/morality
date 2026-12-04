package com.morality.backend.story;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "choices", uniqueConstraints = @UniqueConstraint(name = "uk_choice_scene_position",
        columnNames = {"scene_id", "choice_position"}))
public class Choice {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "scene_id", nullable = false, updatable = false)
    private Scene scene;
    @Column(nullable = false, length = 500)
    private String label;
    @Column(name = "choice_position", nullable = false)
    private int position;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "destination_scene_id")
    private Scene destinationScene;

    protected Choice() { }
    public Choice(Scene scene, String label, int position, Scene destinationScene) {
        this.scene = scene; update(label, position, destinationScene);
    }
    public void update(String label, int position, Scene destinationScene) {
        this.label = label; this.position = position; this.destinationScene = destinationScene;
    }
    public void setPosition(int position) { this.position = position; }
    public UUID getId() { return id; }
    public Scene getScene() { return scene; }
    public String getLabel() { return label; }
    public int getPosition() { return position; }
    public Scene getDestinationScene() { return destinationScene; }
}
