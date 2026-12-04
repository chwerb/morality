package com.morality.backend.story;

import com.morality.backend.chapter.Chapter;
import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "scenes", indexes = @Index(name = "idx_scene_chapter", columnList = "chapter_id"))
public class Scene {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "chapter_id", nullable = false)
    private Chapter chapter;
    @Column(nullable = false, length = 160)
    private String title;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private SceneType type;
    @Column(nullable = false)
    private double positionX;
    @Column(nullable = false)
    private double positionY;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "next_scene_id")
    private Scene nextScene;
    @Embedded
    private Appearance appearance;

    protected Scene() { }
    public Scene(Chapter chapter, String title, SceneType type, double positionX, double positionY,
                 Scene nextScene, Appearance appearance) {
        update(chapter, title, type, positionX, positionY, nextScene, appearance);
    }
    public void update(Chapter chapter, String title, SceneType type, double positionX, double positionY,
                       Scene nextScene, Appearance appearance) {
        this.chapter = chapter; this.title = title; this.type = type;
        this.positionX = positionX; this.positionY = positionY;
        this.nextScene = nextScene; this.appearance = appearance;
    }
    public UUID getId() { return id; }
    public Chapter getChapter() { return chapter; }
    public String getTitle() { return title; }
    public SceneType getType() { return type; }
    public double getPositionX() { return positionX; }
    public double getPositionY() { return positionY; }
    public Scene getNextScene() { return nextScene; }
    public Appearance getAppearance() { return appearance; }
}
