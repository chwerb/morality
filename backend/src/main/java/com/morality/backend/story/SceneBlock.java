package com.morality.backend.story;

import com.morality.backend.character.Character;
import com.morality.backend.media.MediaAsset;
import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "scene_blocks", uniqueConstraints = @UniqueConstraint(name = "uk_block_scene_position",
        columnNames = {"scene_id", "block_position"}))
public class SceneBlock {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "scene_id", nullable = false, updatable = false)
    private Scene scene;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private BlockType type;
    @Column(name = "block_position", nullable = false)
    private int position;
    @Column(length = 20000)
    private String content;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "character_id")
    private Character character;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "media_asset_id")
    private MediaAsset mediaAsset;
    @Embedded
    private Appearance appearance;

    protected SceneBlock() { }
    public SceneBlock(Scene scene, BlockType type, int position, String content, Character character,
                      MediaAsset mediaAsset, Appearance appearance) {
        this.scene = scene; update(type, position, content, character, mediaAsset, appearance);
    }
    public void update(BlockType type, int position, String content, Character character,
                       MediaAsset mediaAsset, Appearance appearance) {
        this.type = type; this.position = position; this.content = content;
        this.character = character; this.mediaAsset = mediaAsset; this.appearance = appearance;
    }
    public void setPosition(int position) { this.position = position; }
    public UUID getId() { return id; }
    public Scene getScene() { return scene; }
    public BlockType getType() { return type; }
    public int getPosition() { return position; }
    public String getContent() { return content; }
    public Character getCharacter() { return character; }
    public MediaAsset getMediaAsset() { return mediaAsset; }
    public Appearance getAppearance() { return appearance; }
}
