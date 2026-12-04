package com.gymtracker.model;

import java.util.Arrays;
import java.util.List;

/**
 * How body parts are grouped on a training day. Picking any part of a split
 * automatically selects its partner (chest + triceps, back + biceps).
 */
public enum TrainingSplit {
    CHEST_TRICEPS("Chest & Triceps", BodyPart.CHEST, BodyPart.TRICEPS),
    BACK_BICEPS("Back & Biceps", BodyPart.BACK, BodyPart.BICEPS),
    SHOULDERS("Shoulders", BodyPart.SHOULDERS),
    LEGS("Legs", BodyPart.LEGS),
    GLUTES("Glutes", BodyPart.GLUTES),
    ABS("Abs / Core", BodyPart.ABS);

    private final String displayName;
    private final List<BodyPart> parts;

    TrainingSplit(String displayName, BodyPart... parts) {
        this.displayName = displayName;
        this.parts = List.of(parts);
    }

    public String getDisplayName() { return displayName; }
    public List<BodyPart> getParts() { return parts; }
    public BodyPart getPrimary() { return parts.get(0); }

    public static TrainingSplit of(BodyPart part) {
        return Arrays.stream(values())
                .filter(s -> s.parts.contains(part))
                .findFirst()
                .orElseThrow();
    }
}
