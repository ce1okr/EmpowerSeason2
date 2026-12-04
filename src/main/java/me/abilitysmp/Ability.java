package me.abilitysmp;

import net.kyori.adventure.text.format.TextColor;

import java.util.Locale;

public enum Ability {
    STRENGTH("Strength", 0xFF2A2A),
    SPEED("Speed", 0x7FD4FF),
    HEART("Heart", 0xFF69B4),
    LUXURY("Luxury", 0x55FF55),
    FIRE("Fire", 0xFF8C00),
    OCEAN("Ocean", 0x2F5BFF),
    REGENERATION("Regeneration", 0xFFB6C1),
    INVISIBILITY("Invisibility", 0x9B30FF),
    WIND("Wind", 0xFFFFFF),
    HASTE("Haste", 0xFFFF33);

    private final String title;
    private final int rgb;

    Ability(String title, int rgb) {
        this.title = title;
        this.rgb = rgb;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String title() {
        return title;
    }

    public int rgb() {
        return rgb;
    }

    public TextColor textColor() {
        return TextColor.color(rgb);
    }

    public static Ability byId(String id) {
        for (Ability ability : values()) {
            if (ability.id().equalsIgnoreCase(id)) return ability;
        }
        return null;
    }
}
