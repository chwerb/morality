package com.morality.backend.story;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;

public interface SceneRepository extends JpaRepository<Scene, UUID> {
    long countByChapter_Id(UUID chapterId);
    long countByChapter_Experience_Id(UUID experienceId);
    List<Scene> findAllByChapter_Experience_IdOrderByIdAsc(UUID experienceId);
    Optional<Scene> findByIdAndChapter_Experience_Id(UUID id, UUID experienceId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Scene s where s.id = :id and s.chapter.experience.id = :experienceId")
    Optional<Scene> findLocked(@Param("id") UUID id, @Param("experienceId") UUID experienceId);
    boolean existsByNextScene_IdAndIdNot(UUID nextSceneId, UUID excludedId);
}
