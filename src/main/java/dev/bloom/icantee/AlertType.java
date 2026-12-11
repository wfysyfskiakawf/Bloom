package dev.bloom.icantee;

public enum AlertType {
    EE2("ee2", "EE2"),
    EE3("ee3", "EE3"),
    AT1("at1", "AT 1"),
    AT3("at3", "AT 3");

    public final String id;
    public final String label;

    AlertType(String id, String label) {
        this.id = id;
        this.label = label;
    }

    public static AlertType byId(String s) {
        if (s == null) return null;
        for (AlertType t : values()) if (t.id.equalsIgnoreCase(s.replace(" ", ""))) return t;
        return null;
    }
}
