/** Output of Dijkstra: vertex indices in order and their total walking time. */
public final class RouteResult {
    public final boolean reachable;
    public final int[] path;
    public final int totalMinutes;
    public final int exploredVertices;

    public RouteResult(boolean reachable, int[] path, int totalMinutes, int exploredVertices) {
        this.reachable = reachable;
        this.path = path;
        this.totalMinutes = totalMinutes;
        this.exploredVertices = exploredVertices;
    }
}
