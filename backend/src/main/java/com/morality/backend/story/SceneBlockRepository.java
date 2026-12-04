package com.morality.backend.story;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface SceneBlockRepository extends JpaRepository<SceneBlock, UUID> {
    List<SceneBlock> findAllByScene_IdOrderByPositionAscIdAsc(UUID sceneId);
    List<SceneBlock> findAllByScene_Chapter_Experience_IdOrderByPositionAscIdAsc(UUID experienceId);
    Optional<SceneBlock> findByIdAndScene_Id(UUID id, UUID sceneId);
    boolean existsByScene_IdAndPositionAndIdNot(UUID sceneId, int position, UUID id);
    void deleteAllByScene_Id(UUID sceneId);
}
