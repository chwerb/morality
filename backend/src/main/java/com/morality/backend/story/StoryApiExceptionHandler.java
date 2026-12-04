package com.morality.backend.story;

import com.morality.backend.experience.ExperienceApiExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Reuse management problem details without changing the alignment agent's existing advice. */
@RestControllerAdvice(basePackages = {"com.morality.backend.story", "com.morality.backend.storygraph"})
public class StoryApiExceptionHandler extends ExperienceApiExceptionHandler { }
