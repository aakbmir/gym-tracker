package com.gymtracker.model;

import java.util.Arrays;
import java.util.List;

/** The eight muscle groups the tracker knows about. Each one is stored in its own Excel file. */
public enum BodyPart {
    CHEST("chest", "Chest", "#ef4444", "C"),
    TRICEPS("triceps", "Triceps", "#f97316", "T"),
    BACK("back", "Back", "#3b82f6", "B"),
    BICEPS("biceps", "Biceps", "#8b5cf6", "Bi"),
    SHOULDERS("shoulders", "Shoulders", "#14b8a6", "S"),
    LEGS("legs", "Legs", "#22c55e", "L"),
    GLUTES("glutes", "Glutes", "#ec4899", "G"),
    ABS("abs", "Abs", "#eab308", "A");

    private final String slug;
    private final String displayName;
    private final String color;
    private final String initials;

    BodyPart(String slug, String displayName, String color, String initials) {
        this.slug = slug;
        this.displayName = displayName;
        this.color = color;
        this.initials = initials;
    }

    public String getSlug() { return slug; }
    public String getDisplayName() { return displayName; }
    public String getColor() { return color; }
    public String getInitials() { return initials; }

    /** The split this part is trained in (chest goes with triceps, back with biceps). */
    public TrainingSplit getSplit() { return TrainingSplit.of(this); }

    public static BodyPart fromSlug(String slug) {
        return Arrays.stream(values())
                .filter(p -> p.slug.equalsIgnoreCase(slug) || p.name().equalsIgnoreCase(slug))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Unknown body part: " + slug));
    }

    public static List<BodyPart> all() { return List.of(values()); }
}
