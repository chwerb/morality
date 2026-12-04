package com.morality.backend.story;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface ChoiceRepository extends JpaRepository<Choice, UUID> {
    List<Choice> findAllByScene_IdOrderByPositionAscIdAsc(UUID sceneId);
    List<Choice> findAllByScene_Chapter_Experience_IdOrderByPositionAscIdAsc(UUID experienceId);
    Optional<Choice> findByIdAndScene_Id(UUID id, UUID sceneId);
    boolean existsByScene_Id(UUID sceneId);
    boolean existsByDestinationScene_IdAndScene_IdNot(UUID destinationSceneId, UUID sourceId);
    boolean existsByScene_IdAndPositionAndIdNot(UUID sceneId, int position, UUID id);
    void deleteAllByScene_Id(UUID sceneId);
}
