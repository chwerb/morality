package com.morality.backend.story;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

/** A deliberately small allowlist: never store raw CSS, HTML, scripts or arbitrary URLs. */
@Embeddable
public class Appearance {
    public enum Alignment { LEFT, CENTER, RIGHT }

    @Pattern(regexp = "#[0-9a-fA-F]{6}")
    private String backgroundColor;
    @Pattern(regexp = "#[0-9a-fA-F]{6}")
    private String textColor;
    @Enumerated(EnumType.STRING)
    private Alignment alignment;
    @Min(10) @Max(96)
    private Integer fontSize;
    @Min(0) @Max(128)
    private Integer spacing;

    protected Appearance() { }

    @JsonCreator
    public Appearance(@JsonProperty("backgroundColor") String backgroundColor,
                      @JsonProperty("textColor") String textColor,
                      @JsonProperty("alignment") Alignment alignment,
                      @JsonProperty("fontSize") Integer fontSize,
                      @JsonProperty("spacing") Integer spacing) {
        this.backgroundColor = backgroundColor;
        this.textColor = textColor;
        this.alignment = alignment;
        this.fontSize = fontSize;
        this.spacing = spacing;
    }

    @JsonAnySetter
    public void rejectUnsupportedProperty(String name, Object value) {
        throw new IllegalArgumentException("Unsupported appearance property");
    }

    public String getBackgroundColor() { return backgroundColor; }
    public String getTextColor() { return textColor; }
    public Alignment getAlignment() { return alignment; }
    public Integer getFontSize() { return fontSize; }
    public Integer getSpacing() { return spacing; }
}
