/** Read-only snapshots of the actual Dijkstra run, for teaching and presentation. */
public final class DijkstraTrace {
    public static final int INF = Integer.MAX_VALUE / 4;
    public static final class Step {
        public final int current;
        public final int[] dist, previous;
        public final boolean[] visited;
        public final String message;
        public final RouteResult result;
        Step(int current, int[] dist, int[] previous, boolean[] visited, String message, RouteResult result) {
            this.current = current; this.dist = dist.clone(); this.previous = previous.clone();
            this.visited = visited.clone(); this.message = message; this.result = result;
        }
    }
    private final Step[] steps = new Step[CampusGraph.CAPACITY + 2];
    private int count;
    void capture(int current, int[] dist, int[] previous, boolean[] visited, String message, RouteResult result) {
        steps[count++] = new Step(current, dist, previous, visited, message, result);
    }
    public int size() { return count; }
    public Step get(int index) { return steps[index]; }
    /** An isolated, three-vertex induced subgraph copied from the original campus. */
    public static CampusGraph example(CampusGraph campus) {
        CampusGraph demo = new CampusGraph();
        String[] codes = {"R01", "J12", "J09"};
        int[] indices = new int[3];
        for (int i = 0; i < codes.length; i++) {
            indices[i] = -1;
            for (int j = 0; j < campus.size(); j++) if (campus.vertex(j).code.equals(codes[i])) { indices[i] = j; break; }
            if (indices[i] < 0) throw new IllegalArgumentException("Missing example vertex " + codes[i]);
            demo.addVertex(campus.vertex(indices[i]));
        }
        for (int i = 0; i < 3; i++) for (int j = i+1; j < 3; j++) {
            int weight = campus.weight(indices[i], indices[j]);
            if (weight > 0) demo.addEdge(i,j,weight);
        }
        return demo;
    }
}
