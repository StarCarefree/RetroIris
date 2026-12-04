package cn.star.retroiris.iris.realtime;

public enum RealtimeOptionType {
    FLOAT("float"),
    INT("int"),
    BOOL("bool");

    private final String glslType;

    RealtimeOptionType(String glslType) {
        this.glslType = glslType;
    }

    public String glslType() {
        return glslType;
    }

    public static RealtimeOptionType parse(String raw) {
        if (raw == null) {
            return null;
        }
        return switch (raw.trim().toLowerCase()) {
            case "float" -> FLOAT;
            case "int" -> INT;
            case "bool", "boolean" -> BOOL;
            default -> null;
        };
    }
}
