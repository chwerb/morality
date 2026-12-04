package com.morality.backend.chapter;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChapterRepository extends JpaRepository<Chapter, UUID> {

    List<Chapter> findAllByExperience_IdOrderByPositionAsc(UUID experienceId);

    Optional<Chapter> findByIdAndExperience_Id(UUID id, UUID experienceId);

    boolean existsByExperience_Id(UUID experienceId);

    long countByExperience_Id(UUID experienceId);

    boolean existsByExperience_IdAndPosition(UUID experienceId, int position);

    boolean existsByExperience_IdAndPositionAndIdNot(UUID experienceId, int position, UUID id);
}
