package com.morality.backend.experience;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ExperienceRepository extends JpaRepository<Experience, UUID> {

    List<Experience> findAllByOwner_IdOrderByUpdatedAtDescIdAsc(UUID ownerId);
}
