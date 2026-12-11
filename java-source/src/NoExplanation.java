import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class NoExplanation extends JPanel {

    private final List<StepData> steps = new ArrayList<>();
    private int currentStep = 0;

    private final JLabel titleLabel = new JLabel("", SwingConstants.CENTER);
    private final JTextArea routeArea = new JTextArea();

    private final JButton prevButton = new JButton("Previous");
    private final JButton nextButton = new JButton("Next");

    private final GraphPanel graphPanel = new GraphPanel();

    public NoExplanation() {
        setLayout(new BorderLayout());

        buildSteps();
        initUI();
        showStep(0);
    }

    private void initUI() {
        JPanel top = new JPanel(new BorderLayout());
        top.setBorder(new EmptyBorder(12, 16, 8, 16));

        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 24));
        top.add(titleLabel, BorderLayout.CENTER);

        add(top, BorderLayout.NORTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        split.setResizeWeight(0.60);
        split.setDividerLocation(760);

        // LEFT: Graph panel
        JPanel leftPanel = new JPanel(new BorderLayout());
        leftPanel.setBorder(new EmptyBorder(10, 12, 10, 8));
        leftPanel.add(graphPanel, BorderLayout.CENTER);
        split.setLeftComponent(leftPanel);

        // RIGHT: Show routes/candidates ONLY (no explanation or code panels).
        JPanel rightPanel = new JPanel(new BorderLayout(0, 10));
        rightPanel.setBorder(new EmptyBorder(10, 8, 10, 12));

        rightPanel.add(sectionTitle("Routes / Candidates"), BorderLayout.NORTH);
        setupTextArea(routeArea, 16);
        routeArea.setFont(new Font("Segoe UI", Font.PLAIN, 16));
        JScrollPane routeScroll = new JScrollPane(routeArea);
        routeScroll.setVerticalScrollBarPolicy(
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        routeScroll.setHorizontalScrollBarPolicy(
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        routeScroll.getVerticalScrollBar().setUnitIncrement(18);
        rightPanel.add(routeScroll, BorderLayout.CENTER);

        split.setRightComponent(rightPanel);
        add(split, BorderLayout.CENTER);

        // Bottom controls
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBorder(new EmptyBorder(8, 16, 14, 16));

        JLabel hint = new JLabel("Use Next / Previous to highlight each route.");
        hint.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        bottom.add(hint, BorderLayout.WEST);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        prevButton.setFont(new Font("Segoe UI", Font.BOLD, 14));
        nextButton.setFont(new Font("Segoe UI", Font.BOLD, 14));
        prevButton.setPreferredSize(new Dimension(110, 36));
        nextButton.setPreferredSize(new Dimension(110, 36));

        prevButton.addActionListener(this::previousStep);
        nextButton.addActionListener(this::nextStep);

        controls.add(prevButton);
        controls.add(nextButton);
        bottom.add(controls, BorderLayout.EAST);

        add(bottom, BorderLayout.SOUTH);
    }

    private JLabel sectionTitle(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 16));
        lbl.setBorder(new EmptyBorder(0, 0, 6, 0));
        return lbl;
    }

    private void setupTextArea(JTextArea area, int rows) {
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setEditable(false);
        area.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        area.setRows(rows);
        area.setBackground(new Color(250, 250, 250));
        area.setBorder(new EmptyBorder(10, 10, 10, 10));
    }

    private void previousStep(ActionEvent e) {
        if (currentStep > 0) {
            showStep(currentStep - 1);
        }
    }

    private void nextStep(ActionEvent e) {
        if (currentStep < steps.size() - 1) {
            showStep(currentStep + 1);
        }
    }

    private void showStep(int index) {
        currentStep = index;
        StepData step = steps.get(index);

        titleLabel.setText("Step " + (index + 1) + " — " + step.title);
        routeArea.setText(step.routeText);
        routeArea.setCaretPosition(0);

        graphPanel.setStep(step);

        prevButton.setEnabled(index > 0);
        nextButton.setEnabled(index < steps.size() - 1);
    }

    private void buildSteps() {
        // Graph model
        List<NodeData> nodes = Arrays.asList(
                new NodeData("S", "Main Gate", 90, 280),
                new NodeData("A", "Library", 250, 150),
                new NodeData("B", "Cafeteria", 250, 400),
                new NodeData("C", "Student Centre", 450, 150),
                new NodeData("D", "Faculty Block", 450, 400),
                new NodeData("T", "Residence Beta", 630, 280)
        );

        List<EdgeData> baseEdges = Arrays.asList(
                new EdgeData("S", "A", 3),
                new EdgeData("S", "B", 4),
                new EdgeData("A", "C", 2),
                new EdgeData("B", "D", 2),
                new EdgeData("C", "T", 4),
                new EdgeData("D", "T", 3),
                new EdgeData("A", "D", 5),
                new EdgeData("B", "C", 4),
                new EdgeData("C", "D", 2)
        );

        // Generate the complete simple-path ranking for this SMALL teaching graph.
        // DFS is used here only to prepare the exhaustive demonstration.
        // The real campus application uses Yen's algorithm to request the K best routes.
        List<RouteOption> allRoutes = enumerateSimplePaths(baseEdges, "S", "T");
        List<String> route1 = allRoutes.get(0).vertices;  // S-A-C-T, 9
        List<String> route2 = allRoutes.get(1).vertices;  // S-B-D-T, 9
        List<String> route3 = allRoutes.get(2).vertices;  // S-A-C-D-T, 10
        List<String> route4 = allRoutes.get(3).vertices;  // S-A-D-T, 11

        steps.add(new StepData(
                "What Yen's Algorithm Does",
                "Our application does not only calculate one shortest route. "
                        + "It also allows users to compare several different routes between the same two locations.\n\n"
                        + "To implement this functionality, we use Yen's K-Shortest Simple Paths Algorithm.\n\n"
                        + "In this example, the user wants to travel from Main Gate to Residence Beta. "
                        + "The graph shows possible campus connections and their walking times.",
                "Start: Main Gate (S)\n"
                        + "Destination: Residence Beta (T)\n\n"
                        + "Goal:\n"
                        + "Find multiple distinct routes in ascending order of total weight.",
                "Method in our system:\n"
                        + "alternativePaths(start, finish, requested)\n\n"
                        + "Idea:\n"
                        + "1. Find the shortest path first.\n"
                        + "2. Generate alternative simple paths.\n"
                        + "3. Rank them by total weight.",
                nodes, baseEdges,
                null, null, null,
                "S", "T"
        ));

        steps.add(new StepData(
                "Run Dijkstra First",
                "First, Dijkstra's algorithm is executed to identify the initial shortest route.\n\n"
                        + "Here, Dijkstra finds the first best route from Main Gate to Residence Beta.",
                "Route 1 (initial shortest route):\n"
                        + "S → A → C → T\n"
                        + "Main Gate → Library → Student Centre → Residence Beta\n"
                        + "Total weight = 3 + 2 + 4 = 9",
                "First shortest route:\n"
                        + "RouteResult first = shortestPath(start, finish);",
                nodes, baseEdges,
                route1, null, null,
                "S", "T"
        ));

        steps.add(new StepData(
                "Examine Deviations",
                "Next, Yen's algorithm examines possible deviations from the previously identified route.\n\n"
                        + "It chooses a spur node from the current best route and tries to build a different route from that point.",
                "Current best route:\n"
                        + "R1 = S → A → C → T (9)\n\n"
                        + "Possible spur nodes along R1:\n"
                        + "- S\n"
                        + "- A\n"
                        + "- C",
                "For each route already chosen:\n"
                        + "for each spur node in the route:\n"
                        + "    rootPath = prefix of the route\n"
                        + "    spurPath = new shortest path from spur node to destination",
                nodes, baseEdges,
                route1, null, Arrays.asList("S", "A", "C"),
                "S", "T"
        ));

        steps.add(new StepData(
                "Temporarily Exclude Edges / Vertices",
                "To discover alternative routes, Yen's algorithm temporarily excludes certain edges or vertices.\n\n"
                        + "This forces the graph to avoid reproducing the exact same route and explore a different path.",
                "Example:\n"
                        + "If the current root path is S → A,\n"
                        + "the algorithm may temporarily remove edge A → C\n"
                        + "to prevent repeating Route 1 exactly.\n\n"
                        + "Then it searches for another way to reach T.",
                "Idea in code:\n"
                        + "RouteResult candidate = shortestPathAvoiding(\n"
                        + "    spurNode,\n"
                        + "    finish,\n"
                        + "    blockedVertices,\n"
                        + "    blockedEdges\n"
                        + ");",
                nodes, markBlockedEdge(baseEdges, "A", "C"),
                route1, null, Arrays.asList("A"),
                "S", "T"
        ));

        steps.add(new StepData(
                "Generate Candidate Alternatives",
                "The new routes discovered after those temporary exclusions are stored as candidate routes.\n\n"
                        + "At this stage, the algorithm may have several valid alternatives.",
                "Example candidate routes:\n"
                        + "Candidate 1: S → A → D → T = 11\n"
                        + "Candidate 2: S → B → D → T = 9",
                "Candidates are stored, then compared by total weight.\n\n"
                        + "Smallest total weight candidate will be selected next.",
                nodes, baseEdges,
                route1, Arrays.asList(route4, route2), null,
                "S", "T"
        ));

        steps.add(new StepData(
                "Choose the Next Best Route",
                "These alternatives are stored as candidate routes, and the candidate with the smallest total weight is selected as the next route.\n\n"
                        + "In this example, the next best route is S → B → D → T with total weight 9.",
                "Selected next route:\n"
                        + "Route 2: S → B → D → T = 9\n\n"
                        + "Why?\n"
                        + "Because it has the smallest total weight among all remaining candidates.",
                "Chosen route order so far:\n"
                        + "R1 = S → A → C → T (9)\n"
                        + "R2 = S → B → D → T (9)",
                nodes, baseEdges,
                route2, Arrays.asList(route1, route3, route4), null,
                "S", "T"
        ));


        // Keep the original "Repeat the Process" slide, then use NEXT to show
        // each possible simple path individually, without overlapping lines.
        steps.add(new StepData(
                "Repeat the Process",
                "The process continues until the required number of routes is found "
                        + "or no further alternative routes are available.\n\n"
                        + "For this SMALL example, 12 different simple paths exist. "
                        + "Click Next to highlight every possible route one by one, "
                        + "ordered by total weight.\n\n"
                        + "Our real campus system requests up to 8 routes, not every possible path.",
                "The next slides show:\n"
                        + "R1 through R12, one route per click.\n\n"
                        + "Each route has a different sequence of vertices. "
                        + "Some routes may have the same total walking time.",
                "Yen's algorithm repeats until:\n"
                        + "- K routes are found, OR\n"
                        + "- no further candidate path exists.\n\n"
                        + "This visualizer enumerates all 12 simple paths "
                        + "for illustration; the real app uses Yen to find K.",
                nodes, baseEdges,
                route2, null, null,
                "S", "T"
        ));

        // Presentation sequence: every NEXT highlights the next ranked route.
        // Paths are precomputed from the graph, not manually hardcoded.
        for (int i = 0; i < allRoutes.size(); i++) {
            RouteOption current = allRoutes.get(i);
            String route = routeString(current.vertices);

            StringBuilder ranking = new StringBuilder();
            ranking.append("SELECTED: R").append(i + 1)
                    .append(" = ").append(current.minutes).append(" min\n")
                    .append(route).append("\n\n")
                    .append("ALL POSSIBLE SIMPLE PATHS (ranked):\n");
            for (int j = 0; j < allRoutes.size(); j++) {
                RouteOption option = allRoutes.get(j);
                ranking.append(j == i ? "▶ " : "   ");
                ranking.append("R").append(j + 1).append(": ")
                        .append(routeString(option.vertices))
                        .append(" = ").append(option.minutes).append(" min\n");
            }

            steps.add(new StepData(
                    "Explore Route " + (i + 1) + " of " + allRoutes.size(),
                    "The algorithm can return this route when the requested K is large enough.\n\n"
                            + "Click Next to move to another valid simple path. "
                            + "Only the current route is highlighted in blue, "
                            + "so the routes do not overlap.\n\n"
                            + "R" + (i + 1) + ": " + route
                            + "\nTotal estimated walking time: "
                            + current.minutes + " minutes.",
                    ranking.toString(),
                    "Rank R" + (i + 1) + " of " + allRoutes.size() + "\n"
                            + "Total weight = " + weightBreakdown(current.vertices, baseEdges)
                            + " = " + current.minutes + " min\n\n"
                            + "No repeated vertices: valid simple path.\n"
                            + "Real system: alternativePaths(start, finish, K).",
                    nodes, baseEdges,
                    current.vertices, null, null,
                    "S", "T"
            ));
        }

        steps.add(new StepData(
                "Simple Paths Only",
                "Our application displays up to eight different simple paths.\n\n"
                        + "A simple path means that the same vertex cannot be visited more than once within a route.\n\n"
                        + "For example, S → A → C → A → D → T is not allowed, because vertex A is repeated.",
                "Allowed example:\n"
                        + "S → A → D → T\n\n"
                        + "Not allowed:\n"
                        + "S → A → C → A → D → T\n"
                        + "(A is repeated, so it is not a simple path.)",
                "Important rule:\n"
                        + "No repeated vertices in a valid route.",
                nodes, baseEdges,
                route3, null, Arrays.asList("A", "C"),
                "S", "T"
        ));

        steps.add(new StepData(
                "Connect to Our Real System",
                "This is the same concept used in our real Smart Campus Navigation system.\n\n"
                        + "The system displays several ranked routes, recommends the shortest one, and allows the user to choose another route, such as Route 3.\n\n"
                        + "This demonstrates that different paths can connect the same starting point and destination, but may have different total weights.",
                "In our actual application:\n"
                        + "- Up to 8 routes are displayed\n"
                        + "- Route 1 is automatically recommended\n"
                        + "- Users may choose Route 2, Route 3, and so on\n"
                        + "- Travel time updates accordingly",
                "Methods you can mention:\n"
                        + "alternativePaths(...)\n"
                        + "shortestPathAvoiding(...)\n\n"
                        + "Main idea:\n"
                        + "Dijkstra finds the first shortest path.\n"
                        + "Yen's algorithm expands it into multiple ranked alternatives.",
                nodes, baseEdges,
                route1, Arrays.asList(route2, route3, route4), null,
                "S", "T"
        ));
    }

    // Enumerate every simple path ONLY for this tiny classroom example.
    // This is not the implementation of Yen's algorithm.
    private static List<RouteOption> enumerateSimplePaths(
            List<EdgeData> edges, String start, String end) {
        List<RouteOption> results = new ArrayList<>();
        List<String> path = new ArrayList<>();
        path.add(start);
        searchPaths(start, end, 0, path, edges, results);

        // Ties are broken alphabetically, for repeatable presentation order.
        results.sort((a, b) -> {
            int byTime = Integer.compare(a.minutes, b.minutes);
            return byTime != 0 ? byTime
                    : routeString(a.vertices).compareTo(routeString(b.vertices));
        });
        return results;
    }

    private static void searchPaths(String current, String destination,
                                    int minutes, List<String> path,
                                    List<EdgeData> edges, List<RouteOption> results) {
        if (current.equals(destination)) {
            results.add(new RouteOption(new ArrayList<>(path), minutes));
            return;
        }

        for (EdgeData edge : edges) {
            String next = null;
            if (edge.from.equals(current)) next = edge.to;
            else if (edge.to.equals(current)) next = edge.from;

            if (next != null && !path.contains(next)) {
                path.add(next);
                searchPaths(next, destination, minutes + edge.weight,
                        path, edges, results);
                path.remove(path.size() - 1);
            }
        }
    }

    private static String routeString(List<String> path) {
        return String.join(" → ", path);
    }

    private static String weightBreakdown(List<String> path, List<EdgeData> edges) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < path.size(); i++) {
            String a = path.get(i - 1), b = path.get(i);
            boolean found = false;
            for (EdgeData edge : edges) {
                if ((edge.from.equals(a) && edge.to.equals(b))
                        || (edge.from.equals(b) && edge.to.equals(a))) {
                    if (sb.length() > 0) sb.append(" + ");
                    sb.append(edge.weight);
                    found = true;
                    break;
                }
            }
            if (!found) throw new IllegalStateException(
                    "Missing edge: " + a + "-" + b);
        }
        return sb.toString();
    }

    static class RouteOption {
        final List<String> vertices;
        final int minutes;

        RouteOption(List<String> vertices, int minutes) {
            this.vertices = vertices;
            this.minutes = minutes;
        }
    }

    private List<EdgeData> markBlockedEdge(List<EdgeData> edges, String a, String b) {
        List<EdgeData> copy = new ArrayList<>();
        for (EdgeData e : edges) {
            EdgeData c = new EdgeData(e.from, e.to, e.weight);
            if ((e.from.equals(a) && e.to.equals(b)) || (e.from.equals(b) && e.to.equals(a))) {
                c.blocked = true;
            }
            copy.add(c);
        }
        return copy;
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Yen's Algorithm — Graph & Routes");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setContentPane(new NoExplanation());
            frame.setSize(1280, 760);
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}

// ======================= DATA CLASSES =======================

class StepData {
    String title;
    String explanation;
    String routeText;
    String codeText;
    List<NodeData> nodes;
    List<EdgeData> edges;
    List<String> mainRoute;
    List<List<String>> alternativeRoutes;
    List<String> emphasizedNodes;
    String startNode;
    String endNode;

    public StepData(String title, String explanation, String routeText, String codeText,
                    List<NodeData> nodes, List<EdgeData> edges,
                    List<String> mainRoute, List<List<String>> alternativeRoutes,
                    List<String> emphasizedNodes,
                    String startNode, String endNode) {
        this.title = title;
        this.explanation = explanation;
        this.routeText = routeText;
        this.codeText = codeText;
        this.nodes = nodes;
        this.edges = edges;
        this.mainRoute = mainRoute;
        this.alternativeRoutes = alternativeRoutes;
        this.emphasizedNodes = emphasizedNodes;
        this.startNode = startNode;
        this.endNode = endNode;
    }
}

class NodeData {
    String id;
    String label;
    int x;
    int y;

    public NodeData(String id, String label, int x, int y) {
        this.id = id;
        this.label = label;
        this.x = x;
        this.y = y;
    }
}

class EdgeData {
    String from;
    String to;
    int weight;
    boolean blocked = false;

    public EdgeData(String from, String to, int weight) {
        this.from = from;
        this.to = to;
        this.weight = weight;
    }
}

// ======================= GRAPH PANEL =======================

class GraphPanel extends JPanel {
    private StepData step;

    private final Color bg = new Color(247, 249, 252);
    private final Color edgeColor = new Color(170, 180, 190);
    private final Color weightBg = new Color(255, 255, 255);
    private final Color nodeColor = new Color(245, 245, 245);
    private final Color startColor = new Color(79, 170, 92);
    private final Color endColor = new Color(224, 83, 83);
    private final Color mainRouteColor = new Color(47, 106, 230);

    private final Color[] altColors = {
            new Color(246, 161, 34),
            new Color(153, 102, 255),
            new Color(38, 166, 154),
            new Color(233, 30, 99)
    };

    public GraphPanel() {
        setBackground(bg);
    }

    public void setStep(StepData step) {
        this.step = step;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (step == null) return;

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        drawLegend(g2);
        drawEdges(g2);
        drawAlternativeRoutes(g2);
        drawMainRoute(g2);
        drawBlockedEdgesOverlay(g2);
        drawNodes(g2);

        g2.dispose();
    }

    private void drawLegend(Graphics2D g2) {
        int x = 18;
        int y = 16;
        int w = 250;
        int h = 105;

        g2.setColor(Color.WHITE);
        g2.fillRoundRect(x, y, w, h, 16, 16);
        g2.setColor(new Color(220, 225, 232));
        g2.drawRoundRect(x, y, w, h, 16, 16);

        g2.setColor(new Color(30, 42, 56));
        g2.setFont(new Font("Segoe UI", Font.BOLD, 15));
        g2.drawString("Legend", x + 12, y + 22);

        g2.setFont(new Font("Segoe UI", Font.PLAIN, 13));

        g2.setColor(mainRouteColor);
        g2.setStroke(new BasicStroke(4f));
        g2.drawLine(x + 15, y + 40, x + 45, y + 40);
        g2.setColor(new Color(30, 42, 56));
        g2.drawString("Current selected route", x + 56, y + 44);

        g2.setColor(altColors[0]);
        g2.drawLine(x + 15, y + 62, x + 45, y + 62);
        g2.setColor(new Color(30, 42, 56));
        g2.drawString("Alternative candidate route", x + 56, y + 66);

        g2.setColor(new Color(170, 60, 60));
        g2.drawLine(x + 15, y + 84, x + 45, y + 84);
        g2.setColor(new Color(30, 42, 56));
        g2.drawString("Temporarily blocked edge", x + 56, y + 88);
    }

    private void drawEdges(Graphics2D g2) {
        for (EdgeData edge : step.edges) {
            NodeData a = findNode(edge.from);
            NodeData b = findNode(edge.to);
            if (a == null || b == null) continue;

            if (edge.blocked) {
                g2.setColor(new Color(180, 65, 65));
                g2.setStroke(new BasicStroke(3f,
                        BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                        0, new float[]{8f, 8f}, 0));
            } else {
                g2.setColor(edgeColor);
                g2.setStroke(new BasicStroke(2f));
            }

            g2.drawLine(a.x, a.y, b.x, b.y);

            int mx = (a.x + b.x) / 2;
            int my = (a.y + b.y) / 2;

            String label = String.valueOf(edge.weight);
            FontMetrics fm = g2.getFontMetrics(new Font("Segoe UI", Font.BOLD, 12));
            int tw = fm.stringWidth(label);
            int th = fm.getHeight();

            g2.setColor(weightBg);
            g2.fillRoundRect(mx - tw / 2 - 5, my - th / 2, tw + 10, th, 10, 10);
            g2.setColor(new Color(180, 180, 180));
            g2.drawRoundRect(mx - tw / 2 - 5, my - th / 2, tw + 10, th, 10, 10);

            g2.setColor(new Color(35, 35, 35));
            g2.setFont(new Font("Segoe UI", Font.BOLD, 12));
            g2.drawString(label, mx - tw / 2, my + 4);
        }
    }

    private void drawAlternativeRoutes(Graphics2D g2) {
        if (step.alternativeRoutes == null) return;

        for (int i = 0; i < step.alternativeRoutes.size(); i++) {
            List<String> route = step.alternativeRoutes.get(i);
            Color c = altColors[i % altColors.length];
            drawRoute(g2, route, c, 4f, new float[]{10f, 6f});
        }
    }

    private void drawMainRoute(Graphics2D g2) {
        if (step.mainRoute == null) return;
        drawRoute(g2, step.mainRoute, mainRouteColor, 6f, null);
    }

    private void drawRoute(Graphics2D g2, List<String> route, Color color, float width, float[] dash) {
        if (route == null || route.size() < 2) return;

        if (dash == null) {
            g2.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        } else {
            g2.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 0, dash, 0));
        }

        g2.setColor(color);

        for (int i = 0; i < route.size() - 1; i++) {
            NodeData a = findNode(route.get(i));
            NodeData b = findNode(route.get(i + 1));
            if (a == null || b == null) continue;
            g2.drawLine(a.x, a.y, b.x, b.y);
        }
    }

    // Keep a blocked connection visibly crossed out, even when it belongs
    // to the previously selected path shown underneath.
    private void drawBlockedEdgesOverlay(Graphics2D g2) {
        for (EdgeData e : step.edges) {
            if (!e.blocked) continue;
            NodeData a = findNode(e.from);
            NodeData b = findNode(e.to);
            if (a == null || b == null) continue;
            g2.setColor(new Color(180, 55, 55));
            g2.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND, 1f, new float[]{11f, 7f}, 0f));
            g2.drawLine(a.x, a.y, b.x, b.y);
        }
    }

    private void drawNodes(Graphics2D g2) {
        for (NodeData n : step.nodes) {
            int r = 24;
            Color fill = nodeColor;
            Color border = new Color(70, 70, 70);

            if (n.id.equals(step.startNode)) {
                fill = startColor;
                border = startColor.darker();
            } else if (n.id.equals(step.endNode)) {
                fill = endColor;
                border = endColor.darker();
            } else if (step.emphasizedNodes != null && step.emphasizedNodes.contains(n.id)) {
                fill = new Color(255, 242, 170);
                border = new Color(180, 140, 50);
            }

            g2.setColor(fill);
            g2.fillOval(n.x - r, n.y - r, r * 2, r * 2);
            g2.setColor(border);
            g2.setStroke(new BasicStroke(2f));
            g2.drawOval(n.x - r, n.y - r, r * 2, r * 2);

            g2.setColor(Color.BLACK);
            g2.setFont(new Font("Segoe UI", Font.BOLD, 15));
            FontMetrics fm = g2.getFontMetrics();
            int tw = fm.stringWidth(n.id);
            g2.drawString(n.id, n.x - tw / 2, n.y + 5);

            g2.setFont(new Font("Segoe UI", Font.PLAIN, 14));
            String label = n.label;
            int lw = g2.getFontMetrics().stringWidth(label);
            int labelX = Math.max(8, Math.min(n.x - lw / 2,
                    Math.max(8, getWidth() - lw - 8)));
            g2.drawString(label, labelX, n.y + 44);
        }
    }

    private NodeData findNode(String id) {
        for (NodeData n : step.nodes) {
            if (n.id.equals(id)) return n;
        }
        return null;
    }
}