package com.morality.backend.character;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CharacterRepository extends JpaRepository<Character, UUID> {

    List<Character> findAllByExperience_IdOrderByNameAscIdAsc(UUID experienceId);

    Optional<Character> findByIdAndExperience_Id(UUID id, UUID experienceId);

    boolean existsByExperience_Id(UUID experienceId);

    long countByExperience_Id(UUID experienceId);
}
