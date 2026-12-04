package me.abilitysmp;

/** An ability plus whether it is the First (original) version. */
public record Held(Ability ability, boolean first) {

    public String code() {
        return ability.id() + (first ? "_first_ability" : "_ability");
    }

    public String title() {
        return (first ? "First " : "") + ability.title();
    }

    public static Held parse(String code) {
        if (code == null) return null;
        boolean first = code.endsWith("_first_ability");
        String suffix = first ? "_first_ability" : "_ability";
        if (!code.endsWith(suffix)) return null;
        Ability ability = Ability.byId(code.substring(0, code.length() - suffix.length()));
        return ability == null ? null : new Held(ability, first);
    }
}
