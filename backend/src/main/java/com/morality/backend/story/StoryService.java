package com.morality.backend.story;

import com.morality.backend.chapter.Chapter;
import com.morality.backend.chapter.ChapterRepository;
import com.morality.backend.character.CharacterRepository;
import com.morality.backend.experience.ExperienceService;
import com.morality.backend.media.MediaAssetRepository;
import com.morality.backend.storygraph.StoryConfigurationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.function.Function;
import static com.morality.backend.story.StoryDtos.*;

@Service
@Transactional(readOnly = true)
public class StoryService {
    private final ExperienceService experiences;
    private final ChapterRepository chapters;
    private final CharacterRepository characters;
    private final MediaAssetRepository media;
    private final SceneRepository scenes;
    private final SceneBlockRepository blocks;
    private final ChoiceRepository choices;
    private final StoryConfigurationRepository configurations;

    public StoryService(ExperienceService experiences, ChapterRepository chapters, CharacterRepository characters,
                        MediaAssetRepository media, SceneRepository scenes, SceneBlockRepository blocks,
                        ChoiceRepository choices, StoryConfigurationRepository configurations) {
        this.experiences = experiences; this.chapters = chapters; this.characters = characters;
        this.media = media; this.scenes = scenes; this.blocks = blocks; this.choices = choices;
        this.configurations = configurations;
    }

    public List<SceneResponse> listScenes(UUID experienceId) {
        experiences.requireOwnedExperience(experienceId);
        return scenes.findAllByChapter_Experience_IdOrderByIdAsc(experienceId).stream().map(SceneResponse::from).toList();
    }
    public SceneResponse getScene(UUID experienceId, UUID id) {
        experiences.requireOwnedExperience(experienceId);
        return SceneResponse.from(scene(experienceId, id));
    }
    @Transactional
    public SceneResponse createScene(UUID experienceId, SceneRequest r) {
        experiences.requireOwnedExperienceForUpdate(experienceId);
        requireConnectionType(r.type(), r.nextSceneId());
        Scene s = new Scene(chapter(experienceId, r.chapterId()), r.title().strip(), r.type(),
                r.positionX(), r.positionY(), destination(experienceId, r.nextSceneId()), r.appearance());
        return SceneResponse.from(scenes.saveAndFlush(s));
    }
    @Transactional
    public SceneResponse updateScene(UUID experienceId, UUID id, SceneRequest r) {
        Scene s = ownedLockedScene(experienceId, id);
        requireConnectionType(r.type(), r.nextSceneId());
        if (r.type() != SceneType.DECISION && choices.existsByScene_Id(id)) {
            throw invalid("Remove the scene's choices before changing it to a non-decision type");
        }
        s.update(chapter(experienceId, r.chapterId()), r.title().strip(), r.type(),
                r.positionX(), r.positionY(), destination(experienceId, r.nextSceneId()), r.appearance());
        return SceneResponse.from(scenes.saveAndFlush(s));
    }
    @Transactional
    public void deleteScene(UUID experienceId, UUID id) {
        Scene s = ownedLockedScene(experienceId, id);
        if (scenes.existsByNextScene_IdAndIdNot(id, id)
                || choices.existsByDestinationScene_IdAndScene_IdNot(id, id)) {
            throw conflict("Disconnect incoming scene and choice connections before deleting this scene");
        }
        configurations.deleteAll(configurations.findByStartScene_Id(id));
        configurations.flush();
        blocks.deleteAllByScene_Id(id);
        choices.deleteAllByScene_Id(id);
        blocks.flush(); choices.flush();
        // Self-edges disappear with their own scene; external incoming edges are never silently removed.
        scenes.delete(s);
        scenes.flush();
    }

    public List<BlockResponse> listBlocks(UUID experienceId, UUID sceneId) {
        ownedScene(experienceId, sceneId);
        return blocks.findAllByScene_IdOrderByPositionAscIdAsc(sceneId).stream().map(BlockResponse::from).toList();
    }
    public BlockResponse getBlock(UUID experienceId, UUID sceneId, UUID id) {
        ownedScene(experienceId, sceneId);
        return BlockResponse.from(block(sceneId, id));
    }
    @Transactional
    public BlockResponse createBlock(UUID experienceId, UUID sceneId, BlockRequest r) {
        Scene s = ownedLockedScene(experienceId, sceneId);
        checkBlockPosition(sceneId, r.position(), new UUID(0, 0));
        SceneBlock b = new SceneBlock(s, r.type(), r.position(), r.content(),
                character(experienceId, r.characterId()), media(experienceId, r.mediaAssetId()), r.appearance());
        return BlockResponse.from(blocks.saveAndFlush(b));
    }
    @Transactional
    public BlockResponse updateBlock(UUID experienceId, UUID sceneId, UUID id, BlockRequest r) {
        ownedLockedScene(experienceId, sceneId);
        SceneBlock b = block(sceneId, id);
        checkBlockPosition(sceneId, r.position(), id);
        b.update(r.type(), r.position(), r.content(), character(experienceId, r.characterId()),
                media(experienceId, r.mediaAssetId()), r.appearance());
        return BlockResponse.from(blocks.saveAndFlush(b));
    }
    @Transactional
    public void deleteBlock(UUID experienceId, UUID sceneId, UUID id) {
        ownedLockedScene(experienceId, sceneId);
        blocks.delete(block(sceneId, id)); blocks.flush();
    }
    @Transactional
    public List<BlockResponse> orderBlocks(UUID experienceId, UUID sceneId, OrderRequest r) {
        ownedLockedScene(experienceId, sceneId);
        List<SceneBlock> all = blocks.findAllByScene_IdOrderByPositionAscIdAsc(sceneId);
        Map<UUID, SceneBlock> index = requirePermutation(all, SceneBlock::getId, r.ids());
        // Two phases avoid transient unique-key collisions when swapping positions.
        for (int i = 0; i < r.ids().size(); i++) index.get(r.ids().get(i)).setPosition(-i - 1);
        blocks.flush();
        for (int i = 0; i < r.ids().size(); i++) index.get(r.ids().get(i)).setPosition(i + 1);
        blocks.flush();
        return r.ids().stream().map(index::get).map(BlockResponse::from).toList();
    }

    public List<ChoiceResponse> listChoices(UUID experienceId, UUID sceneId) {
        ownedScene(experienceId, sceneId);
        return choices.findAllByScene_IdOrderByPositionAscIdAsc(sceneId).stream().map(ChoiceResponse::from).toList();
    }
    public ChoiceResponse getChoice(UUID experienceId, UUID sceneId, UUID id) {
        ownedScene(experienceId, sceneId);
        return ChoiceResponse.from(choice(sceneId, id));
    }
    @Transactional
    public ChoiceResponse createChoice(UUID experienceId, UUID sceneId, ChoiceRequest r) {
        Scene s = ownedLockedScene(experienceId, sceneId);
        requireDecision(s);
        checkChoicePosition(sceneId, r.position(), new UUID(0, 0));
        return ChoiceResponse.from(choices.saveAndFlush(new Choice(s, r.label().strip(), r.position(),
                destination(experienceId, r.destinationSceneId()))));
    }
    @Transactional
    public ChoiceResponse updateChoice(UUID experienceId, UUID sceneId, UUID id, ChoiceRequest r) {
        Scene s = ownedLockedScene(experienceId, sceneId);
        Choice c = choice(sceneId, id);
        requireDecision(s);
        checkChoicePosition(sceneId, r.position(), id);
        c.update(r.label().strip(), r.position(), destination(experienceId, r.destinationSceneId()));
        return ChoiceResponse.from(choices.saveAndFlush(c));
    }
    @Transactional
    public void deleteChoice(UUID experienceId, UUID sceneId, UUID id) {
        ownedLockedScene(experienceId, sceneId);
        choices.delete(choice(sceneId, id)); choices.flush();
    }
    @Transactional
    public List<ChoiceResponse> orderChoices(UUID experienceId, UUID sceneId, OrderRequest r) {
        ownedLockedScene(experienceId, sceneId);
        List<Choice> all = choices.findAllByScene_IdOrderByPositionAscIdAsc(sceneId);
        Map<UUID, Choice> index = requirePermutation(all, Choice::getId, r.ids());
        for (int i = 0; i < r.ids().size(); i++) index.get(r.ids().get(i)).setPosition(-i - 1);
        choices.flush();
        for (int i = 0; i < r.ids().size(); i++) index.get(r.ids().get(i)).setPosition(i + 1);
        choices.flush();
        return r.ids().stream().map(index::get).map(ChoiceResponse::from).toList();
    }

    private Scene ownedScene(UUID experienceId, UUID id) {
        experiences.requireOwnedExperience(experienceId);
        return scene(experienceId, id);
    }
    private Scene ownedLockedScene(UUID experienceId, UUID id) {
        experiences.requireOwnedExperienceForUpdate(experienceId);
        return scenes.findLocked(id, experienceId).orElseThrow(() -> missing("Scene"));
    }
    private Scene scene(UUID experienceId, UUID id) {
        return scenes.findByIdAndChapter_Experience_Id(id, experienceId).orElseThrow(() -> missing("Scene"));
    }
    private Scene destination(UUID experienceId, UUID id) { return id == null ? null : scene(experienceId, id); }
    private Chapter chapter(UUID experienceId, UUID id) {
        return chapters.findByIdAndExperience_Id(id, experienceId).orElseThrow(() -> missing("Chapter"));
    }
    private com.morality.backend.character.Character character(UUID experienceId, UUID id) {
        return id == null ? null : characters.findByIdAndExperience_Id(id, experienceId)
                .orElseThrow(() -> missing("Character"));
    }
    private com.morality.backend.media.MediaAsset media(UUID experienceId, UUID id) {
        return id == null ? null : media.findByIdAndExperience_Id(id, experienceId)
                .orElseThrow(() -> missing("Media asset"));
    }
    private SceneBlock block(UUID sceneId, UUID id) {
        return blocks.findByIdAndScene_Id(id, sceneId).orElseThrow(() -> missing("Scene block"));
    }
    private Choice choice(UUID sceneId, UUID id) {
        return choices.findByIdAndScene_Id(id, sceneId).orElseThrow(() -> missing("Choice"));
    }
    private void checkBlockPosition(UUID sceneId, int position, UUID excluded) {
        if (blocks.existsByScene_IdAndPositionAndIdNot(sceneId, position, excluded))
            throw conflict("A block already uses this position in the scene");
    }
    private void checkChoicePosition(UUID sceneId, int position, UUID excluded) {
        if (choices.existsByScene_IdAndPositionAndIdNot(sceneId, position, excluded))
            throw conflict("A choice already uses this position in the scene");
    }
    private void requireConnectionType(SceneType type, UUID nextId) {
        if (nextId != null && (type == SceneType.ENDING || type == SceneType.DECISION))
            throw invalid("Ending and decision scenes cannot have default next-scene connections");
    }
    private void requireDecision(Scene s) {
        if (s.getType() != SceneType.DECISION) throw invalid("Choices belong only to decision scenes");
    }
    private <T> Map<UUID, T> requirePermutation(List<T> all, Function<T, UUID> id, List<UUID> requested) {
        Map<UUID, T> index = new HashMap<>();
        all.forEach(item -> index.put(id.apply(item), item));
        if (requested.size() != index.size() || !new HashSet<>(requested).equals(index.keySet()))
            throw invalid("Order must contain every current resource ID exactly once");
        return index;
    }
    private ResponseStatusException missing(String name) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, name + " not found in this parent");
    }
    private ResponseStatusException invalid(String detail) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, detail); }
    private ResponseStatusException conflict(String detail) { return new ResponseStatusException(HttpStatus.CONFLICT, detail); }
}
