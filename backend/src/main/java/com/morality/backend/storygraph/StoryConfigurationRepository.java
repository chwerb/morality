package com.morality.backend.storygraph;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface StoryConfigurationRepository extends JpaRepository<StoryConfiguration, UUID> {
    List<StoryConfiguration> findByStartScene_Id(UUID sceneId);
}
