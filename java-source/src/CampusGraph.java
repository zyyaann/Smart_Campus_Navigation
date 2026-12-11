/**
 * Weighted, undirected graph implemented from scratch with arrays.
 * A matrix entry of 0 means no edge. All walking weights are positive integers.
 * Dijkstra uses O(V^2) time; BFS uses a manually implemented array queue.
 */
public final class CampusGraph {
    public static final int CAPACITY = 60;
    private final CampusLocation[] vertices = new CampusLocation[CAPACITY];
    private final int[][] matrix = new int[CAPACITY][CAPACITY];
    private int size;

    public int size() { return size; }
    public CampusLocation vertex(int index) { checkIndex(index); return vertices[index]; }
    public int weight(int a, int b) { checkIndex(a); checkIndex(b); return matrix[a][b]; }

    public int addVertex(CampusLocation location) {
        if (location == null) throw new IllegalArgumentException("Location is required.");
        if (size >= CAPACITY) throw new IllegalStateException("Graph limit of " + CAPACITY + " reached.");
        if (location.name == null || location.name.trim().isEmpty())
            throw new IllegalArgumentException("Location name cannot be empty.");
        if (location.code == null || location.code.trim().isEmpty())
            throw new IllegalArgumentException("Location code cannot be empty.");
        for (int i = 0; i < size; i++) {
            if (vertices[i].code.equalsIgnoreCase(location.code))
                throw new IllegalArgumentException("Location code already exists: " + location.code);
        }
        vertices[size] = location;
        return size++;
    }

    public void addEdge(int a, int b, int minutes) {
        checkIndex(a);
        checkIndex(b);
        if (a == b) throw new IllegalArgumentException("A location cannot connect to itself.");
        if (minutes <= 0) throw new IllegalArgumentException("Walking time must be positive.");
        matrix[a][b] = minutes;
        matrix[b][a] = minutes;  // undirected graph
    }

    public int countEdges() {
        int count = 0;
        for (int a = 0; a < size; a++)
            for (int b = a + 1; b < size; b++) if (matrix[a][b] > 0) count++;
        return count;
    }

    public RouteResult shortestPath(int start, int finish) {
        return shortestPath(start, finish, null);
    }

    /** Optional observer records the real algorithm, without changing route selection. */
    public RouteResult shortestPath(int start, int finish, DijkstraTrace trace) {
        checkIndex(start);
        checkIndex(finish);
        final int INF = Integer.MAX_VALUE / 4;
        int[] dist = new int[size];
        int[] previous = new int[size];
        boolean[] visited = new boolean[size];
        for (int i = 0; i < size; i++) { dist[i] = INF; previous[i] = -1; }
        dist[start] = 0;
        if (trace != null) trace.capture(-1, dist, previous, visited,
                "Initialize: start = 0; all other distances = infinity.", null);
        int explored = 0;
        for (int k = 0; k < size; k++) {
            int current = -1;
            for (int v = 0; v < size; v++) {
                if (!visited[v] && (current < 0 || dist[v] < dist[current])) current = v;
            }
            if (current == -1 || dist[current] == INF) break;
            visited[current] = true;
            explored++;
            if (current == finish) {
                if (trace != null) trace.capture(current, dist, previous, visited,
                        "Destination " + vertices[current].code + " finalized at " + dist[current] + " min.", null);
                break;
            }
            StringBuilder changes = trace == null ? null : new StringBuilder();
            for (int next = 0; next < size; next++) {
                int weight = matrix[current][next];
                if (weight > 0 && !visited[next] && dist[current] + weight < dist[next]) {
                    if (changes != null) {
                        if (changes.length() > 0) changes.append("; ");
                        changes.append(vertices[next].code).append(": ")
                            .append(dist[next] == INF ? "infinity" : String.valueOf(dist[next]))
                            .append(" -> ").append(dist[current]).append(" + ").append(weight)
                            .append(" = ").append(dist[current] + weight);
                    }
                    dist[next] = dist[current] + weight;
                    previous[next] = current;
                }
            }
            if (trace != null) trace.capture(current, dist, previous, visited,
                    "Select " + vertices[current].code + " (" + dist[current] + " min). " +
                    (changes.length() == 0 ? "No shorter distances found." : "Relax: " + changes), null);
        }
        if (dist[finish] == INF) {
            RouteResult result = new RouteResult(false, new int[0], 0, explored);
            if (trace != null) trace.capture(-1, dist, previous, visited, "No reachable vertices remain. No route exists.", result);
            return result;
        }
        int count = 0;
        for (int p = finish; p != -1; p = previous[p]) count++;
        int[] path = new int[count];
        for (int p = finish, i = count - 1; i >= 0; i--, p = previous[p]) path[i] = p;
        RouteResult result = new RouteResult(true, path, dist[finish], explored);
        if (trace != null) trace.capture(finish, dist, previous, visited,
                "Follow previous[] backwards and reverse the sequence to reconstruct the shortest path.", result);
        return result;
    }

    /**
     * Returns up to requested K lowest-cost SIMPLE paths, sorted by total weight.
     * A simple path never revisits a vertex.  Uses Yen's algorithm: Dijkstra
     * supplies the first result and finds each successive spur path.
     *
     * There can be exponentially many simple paths, so the application displays
     * the best K (at most 12), not literally every possible walk.
     * No java.util collection classes are used.
     */
    public RouteResult[] alternativePaths(int start, int finish, int requested) {
        checkIndex(start);
        checkIndex(finish);
        if (requested < 1) throw new IllegalArgumentException("Choose at least one route.");
        int limit = Math.min(12, requested);
        RouteResult first = shortestPath(start, finish);
        if (!first.reachable) return new RouteResult[0];
        RouteResult[] selected = new RouteResult[limit];
        selected[0] = first;
        int selectedCount = 1;
        // Each iteration contributes at most V-1 new candidates.
        RouteResult[] candidates = new RouteResult[limit * Math.max(1, size)];
        int candidateCount = 0;

        while (selectedCount < limit) {
            RouteResult previous = selected[selectedCount-1];
            for (int spurIndex = 0; spurIndex < previous.path.length-1; spurIndex++) {
                int spur = previous.path[spurIndex];
                boolean[] forbiddenVertices = new boolean[size];
                for (int i = 0; i < spurIndex; i++)
                    forbiddenVertices[previous.path[i]] = true;
                boolean[][] forbiddenEdges = new boolean[size][size];

                // Ignore the next edge of any chosen path sharing this root.
                for (int i = 0; i < selectedCount; i++) {
                    RouteResult already = selected[i];
                    if (already.path.length <= spurIndex) continue;
                    boolean sameRoot = true;
                    for (int j = 0; j <= spurIndex; j++) {
                        if (already.path[j] != previous.path[j]) {
                            sameRoot = false;
                            break;
                        }
                    }
                    if (sameRoot && already.path.length > spurIndex+1) {
                        int a = already.path[spurIndex];
                        int b = already.path[spurIndex+1];
                        forbiddenEdges[a][b] = true;
                        forbiddenEdges[b][a] = true;
                    }
                }

                RouteResult spurRoute = shortestPathAvoiding(spur, finish,
                        forbiddenVertices, forbiddenEdges);
                if (!spurRoute.reachable) continue;
                int[] complete = new int[spurIndex + spurRoute.path.length];
                int total = spurRoute.totalMinutes;
                for (int i = 0; i < spurIndex; i++) {
                    complete[i] = previous.path[i];
                    total += matrix[previous.path[i]][previous.path[i+1]];
                }
                for (int i = 0; i < spurRoute.path.length; i++)
                    complete[spurIndex+i] = spurRoute.path[i];
                RouteResult candidate = new RouteResult(true, complete, total,
                        spurRoute.exploredVertices);
                if (containsPath(selected, selectedCount, candidate) ||
                    containsPath(candidates, candidateCount, candidate)) continue;
                candidates[candidateCount++] = candidate;
            }
            if (candidateCount == 0) break;
            int best = 0;
            for (int i = 1; i < candidateCount; i++) {
                if (compareRoutes(candidates[i], candidates[best]) < 0) best = i;
            }
            selected[selectedCount++] = candidates[best];
            candidates[best] = candidates[--candidateCount];
            candidates[candidateCount] = null;
        }
        RouteResult[] result = new RouteResult[selectedCount];
        for (int i = 0; i < selectedCount; i++) result[i] = selected[i];
        return result;
    }

    private static boolean containsPath(RouteResult[] paths, int count, RouteResult other) {
        for (int i = 0; i < count; i++) {
            int[] a = paths[i].path, b = other.path;
            if (a.length != b.length) continue;
            boolean same = true;
            for (int j = 0; j < a.length; j++) {
                if (a[j] != b[j]) { same = false; break; }
            }
            if (same) return true;
        }
        return false;
    }

    private static int compareRoutes(RouteResult a, RouteResult b) {
        if (a.totalMinutes != b.totalMinutes)
            return Integer.compare(a.totalMinutes, b.totalMinutes);
        if (a.path.length != b.path.length)
            return Integer.compare(a.path.length, b.path.length);
        for (int i = 0; i < a.path.length; i++) {
            if (a.path[i] != b.path[i]) return Integer.compare(a.path[i], b.path[i]);
        }
        return 0;
    }

    /** Dijkstra with temporarily blocked vertices/edges, for Yen's spur paths. */
    private RouteResult shortestPathAvoiding(int start, int finish,
                                               boolean[] blockedVertices,
                                               boolean[][] blockedEdges) {
        final int INF = Integer.MAX_VALUE / 4;
        if (blockedVertices[start] || blockedVertices[finish])
            return new RouteResult(false, new int[0], 0, 0);
        int[] distances = new int[size];
        int[] previous = new int[size];
        boolean[] done = new boolean[size];
        for (int i = 0; i < size; i++) {
            distances[i] = INF;
            previous[i] = -1;
        }
        distances[start] = 0;
        int explored = 0;
        for (int step = 0; step < size; step++) {
            int current = -1;
            for (int i = 0; i < size; i++) {
                if (done[i] || blockedVertices[i]) continue;
                if (current == -1 || distances[i] < distances[current]) current = i;
            }
            if (current < 0 || distances[current] == INF) break;
            done[current] = true;
            explored++;
            if (current == finish) break;
            for (int next = 0; next < size; next++) {
                int minutes = matrix[current][next];
                if (minutes <= 0 || done[next] || blockedVertices[next] ||
                    blockedEdges[current][next]) continue;
                if (distances[current] + minutes < distances[next]) {
                    distances[next] = distances[current] + minutes;
                    previous[next] = current;
                }
            }
        }
        if (distances[finish] == INF)
            return new RouteResult(false, new int[0], 0, explored);
        int length = 0;
        for (int at = finish; at != -1; at = previous[at]) length++;
        int[] path = new int[length];
        for (int at = finish, i = length-1; i >= 0; i--, at = previous[at]) path[i] = at;
        return new RouteResult(true, path, distances[finish], explored);
    }

    /** Visit order of every reachable vertex (including walkway junctions). */
    public int[] breadthFirstSearch(int start) {
        checkIndex(start);
        boolean[] seen = new boolean[size];
        int[] queue = new int[size];
        int[] order = new int[size];
        int front = 0, rear = 0, count = 0;
        queue[rear++] = start;
        seen[start] = true;
        while (front < rear) {
            int current = queue[front++];
            order[count++] = current;
            for (int next = 0; next < size; next++) {
                if (matrix[current][next] > 0 && !seen[next]) {
                    seen[next] = true;
                    queue[rear++] = next;
                }
            }
        }
        int[] result = new int[count];
        for (int i = 0; i < count; i++) result[i] = order[i];
        return result;
    }

    private void checkIndex(int index) {
        if (index < 0 || index >= size) throw new IllegalArgumentException("Invalid vertex index: " + index);
    }

    public static CampusGraph sampleCampus() {
        CampusGraph g = new CampusGraph();
        // 18 clickable places. The map is fictional, inspired by the broad arrangement
        // of an academic campus with a northern gate, central hub and two dorm zones.
        place(g, "G01", "Main Gate", "Entrance", 766, 73);
        place(g, "N01", "Lakeside Park", "Recreation", 564, 252);
        place(g, "N02", "Innovation Centre", "Academic", 1050, 256);
        place(g, "W01", "Sports Complex", "Sports", 320, 466);
        place(g, "W02", "Cafeteria", "Food & Drinks", 526, 465);
        place(g, "W03", "Science Block A", "Academic", 518, 588);
        place(g, "W04", "Science Block B", "Academic", 516, 722);
        place(g, "C01", "Campus Library", "Academic", 899, 462);
        place(g, "C02", "Administration", "Administration", 902, 611);
        place(g, "C03", "Student Centre", "Student Facilities", 787, 748);
        place(g, "E01", "Business Faculty", "Academic", 1091, 615);
        place(g, "E02", "Computing Faculty", "Academic", 1097, 785);
        place(g, "R01", "Residence Alpha", "Residential", 243, 853);
        place(g, "R02", "Residence Beta", "Residential", 1336, 835);
        place(g, "S01", "Health Clinic", "Health", 687, 931);
        place(g, "S02", "Grand Hall", "Student Facilities", 457, 934);
        place(g, "S03", "Botanical Garden", "Recreation", 914, 948);
        place(g, "E03", "Surau", "Student Facilities", 1262, 497);
        // Pathway junctions are genuine Graph vertices but not destination choices.
        junction(g, "J01", 766, 208);
        junction(g, "J02", 766, 348);
        junction(g, "J03", 630, 348);
        junction(g, "J04", 960, 348);
        junction(g, "J05", 766, 565);
        junction(g, "J06", 630, 565);
        junction(g, "J07", 960, 565);
        junction(g, "J08", 766, 831);
        junction(g, "J09", 630, 831);
        junction(g, "J10", 960, 831);
        junction(g, "J11", 354, 565);
        junction(g, "J12", 354, 830);
        junction(g, "J13", 1201, 565);
        junction(g, "J14", 1201, 831);

        // All connections below are *walkable routes* with illustrative minutes.
        // Junction grid: north entry and central / west / east walking corridors.
        connect(g,18,0); connect(g,18,1); connect(g,18,2); connect(g,18,19);
        connect(g,19,20); connect(g,19,21); connect(g,19,22);
        connect(g,20,4); connect(g,20,23);
        connect(g,21,7); connect(g,21,24);
        connect(g,22,23); connect(g,22,24); connect(g,22,25);
        connect(g,23,5); connect(g,23,6); connect(g,23,26); connect(g,23,28);
        connect(g,24,8); connect(g,24,10); connect(g,24,27); connect(g,24,30);
        connect(g,25,9); connect(g,25,26); connect(g,25,27);
        connect(g,26,6); connect(g,26,12); connect(g,26,15); connect(g,26,29);
        connect(g,27,11); connect(g,27,16); connect(g,27,31);
        connect(g,28,3); connect(g,28,5); connect(g,28,29);
        connect(g,29,12); connect(g,29,15);
        connect(g,30,10); connect(g,30,17); connect(g,30,31);
        connect(g,31,11); connect(g,31,13);
        // Useful alternative walkways, to make shortest-path comparisons non-trivial.
        connect(g,4,5); connect(g,7,8); connect(g,8,9); connect(g,9,14);
        connect(g,10,11); connect(g,16,14); connect(g,2,21); connect(g,1,20);
        connect(g,6,15); connect(g,3,12); connect(g,13,17);
        return g;
    }

    private static void place(CampusGraph g, String id, String name, String category, int x, int y) {
        g.addVertex(new CampusLocation(id, name, category, x, y, true, false));
    }
    private static void junction(CampusGraph g, String id, int x, int y) {
        g.addVertex(new CampusLocation(id, "Walkway Junction " + id.substring(1), "Walkway", x, y, false, false));
    }
    private static void connect(CampusGraph g, int a, int b) {
        CampusLocation x = g.vertex(a), y = g.vertex(b);
        // Fictional sample weights based on straight-line segment lengths, not GPS.
        int minutes = Math.max(1, (int)Math.round(Math.hypot(x.x-y.x, x.y-y.y) / 82.0));
        g.addEdge(a, b, minutes);
    }
}
