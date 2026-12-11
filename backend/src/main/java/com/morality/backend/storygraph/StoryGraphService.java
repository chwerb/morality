package com.morality.backend.storygraph;

import com.morality.backend.experience.Experience;
import com.morality.backend.experience.ExperienceService;
import com.morality.backend.story.ChoiceRepository;
import com.morality.backend.story.Scene;
import com.morality.backend.story.SceneBlockRepository;
import com.morality.backend.story.SceneRepository;
import com.morality.backend.story.StoryDtos.BlockResponse;
import com.morality.backend.story.StoryDtos.ChoiceResponse;
import com.morality.backend.story.StoryDtos.SceneResponse;
import com.morality.backend.storygraph.GraphDtos.GraphResponse;
import com.morality.backend.storygraph.GraphDtos.StartSceneRequest;
import com.morality.backend.storygraph.GraphDtos.StartSceneResponse;
import com.morality.backend.storygraph.GraphDtos.ValidationResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class StoryGraphService {
    private final ExperienceService experiences;
    private final StoryConfigurationRepository configurations;
    private final SceneRepository scenes;
    private final SceneBlockRepository blocks;
    private final ChoiceRepository choices;
    private final StoryGraphValidator validator;

    public StoryGraphService(ExperienceService experiences, StoryConfigurationRepository configurations,
                             SceneRepository scenes, SceneBlockRepository blocks, ChoiceRepository choices,
                             StoryGraphValidator validator) {
        this.experiences = experiences;
        this.configurations = configurations;
        this.scenes = scenes;
        this.blocks = blocks;
        this.choices = choices;
        this.validator = validator;
    }

    public StartSceneResponse getStartScene(UUID experienceId) {
        experiences.requireOwnedExperience(experienceId);
        return new StartSceneResponse(experienceId, startSceneId(experienceId));
    }

    @Transactional
    public StartSceneResponse setStartScene(UUID experienceId, StartSceneRequest request) {
        Experience experience = experiences.requireOwnedExperienceForUpdate(experienceId);
        if (request.startSceneId() == null) {
            configurations.findById(experienceId).ifPresent(configurations::delete);
            configurations.flush();
            return new StartSceneResponse(experienceId, null);
        }
        Scene scene = scenes.findByIdAndChapter_Experience_Id(request.startSceneId(), experienceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Start scene must belong to this experience"));
        StoryConfiguration configuration = configurations.findById(experienceId)
                .orElseGet(() -> new StoryConfiguration(experience, scene));
        configuration.setStartScene(scene);
        configurations.saveAndFlush(configuration);
        return new StartSceneResponse(experienceId, scene.getId());
    }

    public GraphResponse getGraph(UUID experienceId) {
        experiences.requireOwnedExperience(experienceId);
        return new GraphResponse(experienceId, startSceneId(experienceId),
                scenes.findAllByChapter_Experience_IdOrderByIdAsc(experienceId).stream().map(SceneResponse::from).toList(),
                blocks.findAllByScene_Chapter_Experience_IdOrderByPositionAscIdAsc(experienceId).stream().map(BlockResponse::from).toList(),
                choices.findAllByScene_Chapter_Experience_IdOrderByPositionAscIdAsc(experienceId).stream().map(ChoiceResponse::from).toList());
    }

    @Transactional
    public ValidationResponse validate(UUID experienceId) {
        experiences.requireOwnedExperienceForUpdate(experienceId);
        return validator.validate(experienceId, startSceneId(experienceId),
                scenes.findAllByChapter_Experience_IdOrderByIdAsc(experienceId),
                blocks.findAllByScene_Chapter_Experience_IdOrderByPositionAscIdAsc(experienceId),
                choices.findAllByScene_Chapter_Experience_IdOrderByPositionAscIdAsc(experienceId));
    }

    private UUID startSceneId(UUID experienceId) {
        return configurations.findById(experienceId).map(StoryConfiguration::getStartScene).map(Scene::getId).orElse(null);
    }
}
