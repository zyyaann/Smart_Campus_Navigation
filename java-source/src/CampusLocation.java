/** A vertex in the fictional campus walking network. */
public final class CampusLocation {
    public final String code;
    public final String name;
    public final String category;
    public final int x;
    public final int y;
    public final boolean destination;
    public final boolean custom;

    public CampusLocation(String code, String name, String category,
                          int x, int y, boolean destination, boolean custom) {
        this.code = code;
        this.name = name;
        this.category = category;
        this.x = x;
        this.y = y;
        this.destination = destination;
        this.custom = custom;
    }

    @Override public String toString() { return code + "  |  " + name; }
}
