import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;

public class BFSVisualizer extends JPanel {

    // =========================================================================
    // 1. DATA STRUCTURES FOR NODES, EDGES & BFS STEPS
    // =========================================================================
    static class Node {
        String id, name;
        int level, x, y;
        Node(String id, String name, int level, int x, int y) {
            this.id = id; this.name = name; this.level = level; this.x = x; this.y = y;
        }
    }

    static class Edge {
        String u, v, weight;
        Edge(String u, String v, String weight) {
            this.u = u; this.v = v; this.weight = weight;
        }
    }

    static class TraceRow {
        String dequeued, enqueued, queueAfter;
        TraceRow(String d, String e, String q) {
            this.dequeued = d; this.enqueued = e; this.queueAfter = q;
        }
    }

    static class StepState {
        String activeNode;
        List<String> visitedOrder;
        List<String> inQueue;
        List<String[]> activeEdges;
        List<TraceRow> tableRows;
        int frontIdx, rearIdx;

        StepState(String activeNode, List<String> visitedOrder, List<String> inQueue,
                  List<String[]> activeEdges, List<TraceRow> tableRows, int frontIdx, int rearIdx) {
            this.activeNode = activeNode;
            this.visitedOrder = visitedOrder;
            this.inQueue = inQueue;
            this.activeEdges = activeEdges;
            this.tableRows = tableRows;
            this.frontIdx = frontIdx;
            this.rearIdx = rearIdx;
        }
    }

    // =========================================================================
    // 2. CAMPUS GRAPH DATA & STEP STATES
    // =========================================================================
    private final List<Node> nodes = Arrays.asList(
        new Node("G01", "Main Gate",      0, 75,  220),
        new Node("J01", "Junction 01",    1, 205, 220),
        new Node("N01", "Lakeside Park",  2, 345, 95),
        new Node("N02", "Innovation Ctr", 2, 345, 220),
        new Node("J02", "Junction 02",    2, 345, 345),
        new Node("A01", "Academic Blk A", 3, 495, 155),
        new Node("C01", "Central Library",3, 495, 310),
        new Node("R02", "Residence Beta", 4, 635, 235)
    );

    private final List<Edge> edges = Arrays.asList(
        new Edge("G01", "J01", "2m"),
        new Edge("J01", "N01", "3m"),
        new Edge("J01", "N02", "4m"),
        new Edge("J01", "J02", "2m"),
        new Edge("N01", "A01", "5m"),
        new Edge("N02", "A01", "3m"),
        new Edge("J02", "A01", "4m"),
        new Edge("J02", "C01", "3m"),
        new Edge("A01", "R02", "4m"),
        new Edge("C01", "R02", "3m")
    );

    private final List<StepState> steps = new ArrayList<>();
    private int currentStep = 0;
    private javax.swing.Timer autoTimer;

    // UI Components
    private GraphCanvas graphCanvas;
    private JPanel queueBoxesPanel;
    private JLabel queuePointerLabel;
    private JLabel bfsOrderLabel;
    private DefaultTableModel tableModel;
    private JTable traceTable;
    private JLabel stepCounterLabel;
    private JButton btnPrev, btnNext, btnAuto, btnReset;

    public BFSVisualizer() {
        initSteps();
        initUI();
        refreshView();
    }

    private void initSteps() {
        TraceRow r1 = new TraceRow("G01", "J01", "J01");
        TraceRow r2 = new TraceRow("J01", "N01, N02, J02", "N01, N02, J02");
        TraceRow r3 = new TraceRow("N01", "A01", "N02, J02, A01");
        TraceRow r4 = new TraceRow("N02", "—", "J02, A01");
        TraceRow r5 = new TraceRow("J02", "C01", "A01, C01");
        TraceRow r6 = new TraceRow("A01", "R02", "C01, R02");
        TraceRow r7 = new TraceRow("C01", "—", "R02");
        TraceRow r8 = new TraceRow("R02", "—", "(empty)");

        // Step 0: Initial
        steps.add(new StepState(null, Collections.emptyList(), Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList(), 0, 0));

        // Step 1: Enqueue G01
        steps.add(new StepState(null, Collections.emptyList(), Arrays.asList("G01"),
                Collections.emptyList(), Collections.emptyList(), 0, 1));

        // Step 2: Dequeue G01
        steps.add(new StepState("G01", Arrays.asList("G01"), Arrays.asList("J01"),
                Collections.singletonList(new String[]{"G01", "J01"}),
                Arrays.asList(r1), 1, 2));

        // Step 3: Dequeue J01
        steps.add(new StepState("J01", Arrays.asList("G01", "J01"), Arrays.asList("N01", "N02", "J02"),
                Arrays.asList(new String[]{"J01", "N01"}, new String[]{"J01", "N02"}, new String[]{"J01", "J02"}),
                Arrays.asList(r1, r2), 2, 5));

        // Step 4: Dequeue N01
        steps.add(new StepState("N01", Arrays.asList("G01", "J01", "N01"), Arrays.asList("N02", "J02", "A01"),
                Collections.singletonList(new String[]{"N01", "A01"}),
                Arrays.asList(r1, r2, r3), 3, 6));

        // Step 5: Dequeue N02
        steps.add(new StepState("N02", Arrays.asList("G01", "J01", "N01", "N02"), Arrays.asList("J02", "A01"),
                Collections.emptyList(),
                Arrays.asList(r1, r2, r3, r4), 4, 6));

        // Step 6: Dequeue J02
        steps.add(new StepState("J02", Arrays.asList("G01", "J01", "N01", "N02", "J02"), Arrays.asList("A01", "C01"),
                Collections.singletonList(new String[]{"J02", "C01"}),
                Arrays.asList(r1, r2, r3, r4, r5), 5, 7));

        // Step 7: Dequeue A01
        steps.add(new StepState("A01", Arrays.asList("G01", "J01", "N01", "N02", "J02", "A01"), Arrays.asList("C01", "R02"),
                Collections.singletonList(new String[]{"A01", "R02"}),
                Arrays.asList(r1, r2, r3, r4, r5, r6), 6, 8));

        // Step 8: Dequeue C01
        steps.add(new StepState("C01", Arrays.asList("G01", "J01", "N01", "N02", "J02", "A01", "C01"), Arrays.asList("R02"),
                Collections.emptyList(),
                Arrays.asList(r1, r2, r3, r4, r5, r6, r7), 7, 8));

        // Step 9: Dequeue R02 (Complete)
        steps.add(new StepState("R02", Arrays.asList("G01", "J01", "N01", "N02", "J02", "A01", "C01", "R02"), Collections.emptyList(),
                Collections.emptyList(),
                Arrays.asList(r1, r2, r3, r4, r5, r6, r7, r8), 8, 8));
    }

    // =========================================================================
    // 3. SINGLE-PAGE CLEAN UI (NO TOP HEADER BAR)
    // =========================================================================
    private void initUI() {

        Color bgSlate = new Color(248, 250, 252);
        Color cardBg = Color.WHITE;
        Color borderCol = new Color(226, 232, 240);

        JPanel root = new JPanel(new BorderLayout(14, 12));
        root.setBackground(bgSlate);
        root.setBorder(new EmptyBorder(14, 16, 14, 16));
        setLayout(new BorderLayout());
        add(root, BorderLayout.CENTER);

        // --- MAIN SPLIT CONTENT (LEFT: GRAPH, RIGHT: QUEUE & TRACE TABLE) ---
        JPanel mainGrid = new JPanel(new GridBagLayout());
        mainGrid.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weighty = 1.0;

        // Left Card: Graph Panel (58% width)
        JPanel leftCard = createCardPanel(borderCol, cardBg);
        leftCard.setLayout(new BorderLayout(0, 8));
        leftCard.setBorder(new CompoundBorder(new LineBorder(borderCol, 1, true), new EmptyBorder(12, 14, 10, 14)));

        JPanel leftTop = new JPanel(new BorderLayout());
        leftTop.setOpaque(false);
        JLabel graphTitle = new JLabel("UiTM Kampus Tapah Sub-Graph (Level-by-Level)");
        graphTitle.setFont(new Font("SansSerif", Font.BOLD, 15));
        graphTitle.setForeground(new Color(15, 23, 42));
        JLabel weightTag = new JLabel("  Weights ignored by BFS  ");
        weightTag.setFont(new Font("SansSerif", Font.BOLD, 11));
        weightTag.setForeground(new Color(146, 64, 14));
        weightTag.setBackground(new Color(254, 243, 199));
        weightTag.setOpaque(true);
        weightTag.setBorder(new LineBorder(new Color(253, 230, 138), 1, true));
        leftTop.add(graphTitle, BorderLayout.WEST);
        leftTop.add(weightTag, BorderLayout.EAST);

        graphCanvas = new GraphCanvas();
        JPanel legendPanel = buildLegendPanel();

        leftCard.add(leftTop, BorderLayout.NORTH);
        leftCard.add(graphCanvas, BorderLayout.CENTER);
        leftCard.add(legendPanel, BorderLayout.SOUTH);

        gbc.gridx = 0;
        gbc.weightx = 0.58;
        gbc.insets = new Insets(0, 0, 0, 12);
        mainGrid.add(leftCard, gbc);

        // Right Column: FIFO Queue + Trace Table (42% width)
        JPanel rightCol = new JPanel(new BorderLayout(0, 12));
        rightCol.setOpaque(false);

        // Top Right Card: FIFO Queue
        JPanel queueCard = createCardPanel(borderCol, cardBg);
        queueCard.setLayout(new BorderLayout(0, 8));
        queueCard.setBorder(new CompoundBorder(new LineBorder(borderCol, 1, true), new EmptyBorder(12, 14, 12, 14)));

        JPanel qHeader = new JPanel(new BorderLayout());
        qHeader.setOpaque(false);
        JLabel qTitle = new JLabel("ARRAY-BASED FIFO QUEUE");
        qTitle.setFont(new Font("SansSerif", Font.BOLD, 12));
        qTitle.setForeground(new Color(51, 65, 85));
        queuePointerLabel = new JLabel("front = 0, rear = 0");
        queuePointerLabel.setFont(new Font("Monospaced", Font.PLAIN, 12));
        queuePointerLabel.setForeground(new Color(100, 116, 139));
        qHeader.add(qTitle, BorderLayout.WEST);
        qHeader.add(queuePointerLabel, BorderLayout.EAST);

        JPanel qBoxWrapper = new JPanel(new BorderLayout(0, 4));
        qBoxWrapper.setBackground(new Color(248, 250, 252));
        qBoxWrapper.setBorder(new CompoundBorder(new LineBorder(borderCol, 1, true), new EmptyBorder(8, 10, 8, 10)));

        JPanel dirLabels = new JPanel(new BorderLayout());
        dirLabels.setOpaque(false);
        JLabel lblFront = new JLabel("← Front (Dequeue)");
        lblFront.setFont(new Font("SansSerif", Font.BOLD, 11));
        lblFront.setForeground(new Color(15, 118, 110));
        JLabel lblRear = new JLabel("Rear (Enqueue) ←");
        lblRear.setFont(new Font("SansSerif", Font.BOLD, 11));
        lblRear.setForeground(new Color(180, 83, 9));
        dirLabels.add(lblFront, BorderLayout.WEST);
        dirLabels.add(lblRear, BorderLayout.EAST);

        queueBoxesPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        queueBoxesPanel.setOpaque(false);
        queueBoxesPanel.setPreferredSize(new Dimension(100, 48));

        qBoxWrapper.add(dirLabels, BorderLayout.NORTH);
        qBoxWrapper.add(queueBoxesPanel, BorderLayout.CENTER);

        queueCard.add(qHeader, BorderLayout.NORTH);
        queueCard.add(qBoxWrapper, BorderLayout.CENTER);

        // Bottom Right Card: Traversal Output & 3-Column Trace Table
        JPanel tableCard = createCardPanel(borderCol, cardBg);
        tableCard.setLayout(new BorderLayout(0, 10));
        tableCard.setBorder(new CompoundBorder(new LineBorder(borderCol, 1, true), new EmptyBorder(12, 14, 12, 14)));

        JPanel orderPanel = new JPanel(new BorderLayout(0, 4));
        orderPanel.setOpaque(false);
        JLabel orderCaption = new JLabel("BFS ORDER FROM G01:");
        orderCaption.setFont(new Font("SansSerif", Font.BOLD, 11));
        orderCaption.setForeground(new Color(100, 116, 139));
        bfsOrderLabel = new JLabel("—");
        bfsOrderLabel.setFont(new Font("Monospaced", Font.BOLD, 13));
        bfsOrderLabel.setForeground(new Color(15, 118, 110));
        orderPanel.add(orderCaption, BorderLayout.NORTH);
        orderPanel.add(bfsOrderLabel, BorderLayout.CENTER);

        String[] cols = {"Dequeue and visit", "New neighbours enqueued", "Queue after"};
        tableModel = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        traceTable = new JTable(tableModel);
        traceTable.setRowHeight(28);
        traceTable.setFont(new Font("Monospaced", Font.PLAIN, 12));
        traceTable.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 12));
        traceTable.getTableHeader().setBackground(new Color(241, 245, 249));
        traceTable.getTableHeader().setForeground(new Color(51, 65, 85));
        traceTable.setGridColor(borderCol);
        traceTable.setShowGrid(true);

        // Highlight latest row cleanly
        traceTable.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, false, false, row, column);
                boolean isLast = (row == table.getRowCount() - 1);
                c.setBackground(isLast ? new Color(240, 253, 250) : Color.WHITE);
                if (column == 0) {
                    c.setFont(new Font("Monospaced", Font.BOLD, 12));
                    c.setForeground(isLast ? new Color(17, 94, 89) : new Color(15, 23, 42));
                } else if (column == 1 && !"—".equals(value)) {
                    c.setFont(new Font("Monospaced", Font.BOLD, 12));
                    c.setForeground(new Color(180, 83, 9));
                } else {
                    c.setFont(new Font("Monospaced", Font.PLAIN, 12));
                    c.setForeground(new Color(51, 65, 85));
                }
                ((JLabel) c).setBorder(new EmptyBorder(0, 8, 0, 8));
                return c;
            }
        });

        JScrollPane scrollPane = new JScrollPane(traceTable);
        scrollPane.setBorder(new LineBorder(borderCol, 1));
        scrollPane.getViewport().setBackground(Color.WHITE);

        tableCard.add(orderPanel, BorderLayout.NORTH);
        tableCard.add(scrollPane, BorderLayout.CENTER);

        rightCol.add(queueCard, BorderLayout.NORTH);
        rightCol.add(tableCard, BorderLayout.CENTER);

        gbc.gridx = 1;
        gbc.weightx = 0.42;
        gbc.insets = new Insets(0, 0, 0, 0);
        mainGrid.add(rightCol, gbc);

        root.add(mainGrid, BorderLayout.CENTER);

        // --- BOTTOM COMPACT CONTROL BAR ---
        JPanel controlBar = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 4));
        controlBar.setOpaque(false);

        stepCounterLabel = new JLabel("Step 0 of 9");
        stepCounterLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        stepCounterLabel.setForeground(new Color(51, 65, 85));
        stepCounterLabel.setBorder(new EmptyBorder(0, 0, 0, 8));

        btnPrev = styleButton("◀ Prev", Color.WHITE, new Color(51, 65, 85), borderCol);
        btnNext = styleButton("Next Step ▶", new Color(13, 148, 136), Color.WHITE, new Color(13, 148, 136));
        btnAuto = styleButton("▶ Auto Play", new Color(238, 242, 255), new Color(67, 56, 202), new Color(199, 210, 254));
        btnReset = styleButton("Reset", Color.WHITE, new Color(71, 85, 105), borderCol);

        btnPrev.addActionListener(e -> prevStep());
        btnNext.addActionListener(e -> nextStep());
        btnAuto.addActionListener(e -> toggleAutoPlay());
        btnReset.addActionListener(e -> resetSimulation());

        controlBar.add(stepCounterLabel);
        controlBar.add(btnPrev);
        controlBar.add(btnNext);
        controlBar.add(btnAuto);
        controlBar.add(btnReset);

        root.add(controlBar, BorderLayout.SOUTH);

        // Keyboard Arrow Support (Left/Right/Space)
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
            if (!BFSVisualizer.this.isShowing()) return false;
            if (e.getID() == KeyEvent.KEY_PRESSED) {
                if (e.getKeyCode() == KeyEvent.VK_RIGHT || e.getKeyCode() == KeyEvent.VK_SPACE) {
                    nextStep();
                    return true;
                } else if (e.getKeyCode() == KeyEvent.VK_LEFT) {
                    prevStep();
                    return true;
                }
            }
            return false;
        });
    }

    private JPanel createCardPanel(Color borderCol, Color bg) {
        JPanel p = new JPanel();
        p.setBackground(bg);
        p.setBorder(new LineBorder(borderCol, 1, true));
        return p;
    }

    private JButton styleButton(String text, Color bg, Color fg, Color border) {
        JButton b = new JButton(text);
        b.setFont(new Font("SansSerif", Font.BOLD, 13));
        b.setBackground(bg);
        b.setForeground(fg);
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(new CompoundBorder(new LineBorder(border, 1, true), new EmptyBorder(7, 16, 7, 16)));
        return b;
    }

    private JPanel buildLegendPanel() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 2));
        p.setOpaque(false);
        p.add(legendDot("Unvisited", Color.WHITE, new Color(203, 213, 225)));
        p.add(legendDot("In Queue", new Color(254, 243, 199), new Color(217, 119, 6)));
        p.add(legendDot("Dequeued & Visiting", new Color(13, 148, 136), new Color(17, 94, 89)));
        p.add(legendDot("Visited", new Color(209, 250, 229), new Color(5, 150, 105)));
        return p;
    }

    private JPanel legendDot(String label, Color fill, Color stroke) {
        JPanel item = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        item.setOpaque(false);
        JPanel dot = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(fill);
                g2.fillOval(1, 1, 11, 11);
                g2.setColor(stroke);
                g2.setStroke(new BasicStroke(1.8f));
                g2.drawOval(1, 1, 11, 11);
            }
        };
        dot.setPreferredSize(new Dimension(14, 14));
        dot.setOpaque(false);
        JLabel txt = new JLabel(label);
        txt.setFont(new Font("SansSerif", Font.PLAIN, 11));
        txt.setForeground(new Color(71, 85, 105));
        item.add(dot);
        item.add(txt);
        return item;
    }

    // =========================================================================
    // 4. UPDATE VIEW ON STEP CHANGE
    // =========================================================================
    private void refreshView() {
        StepState state = steps.get(currentStep);
        int maxStep = steps.size() - 1;

        stepCounterLabel.setText("Step " + currentStep + " of " + maxStep);
        btnPrev.setEnabled(currentStep > 0);
        btnNext.setEnabled(currentStep < maxStep);

        if (currentStep == maxStep && autoTimer != null) {
            stopAutoPlay();
        }

        // Update Queue Boxes
        queuePointerLabel.setText("front = " + state.frontIdx + ", rear = " + state.rearIdx);
        queueBoxesPanel.removeAll();
        if (state.inQueue.isEmpty()) {
            JLabel emptyLbl = new JLabel(currentStep == maxStep ? "(empty) — traversal complete" : "(empty)");
            emptyLbl.setFont(new Font("Monospaced", Font.ITALIC, 12));
            emptyLbl.setForeground(new Color(148, 163, 184));
            queueBoxesPanel.add(emptyLbl);
        } else {
            for (int i = 0; i < state.inQueue.size(); i++) {
                String code = state.inQueue.get(i);
                boolean isFront = (i == 0);
                JPanel cell = new JPanel(new BorderLayout());
                cell.setBackground(isFront ? new Color(254, 243, 199) : Color.WHITE);
                cell.setBorder(new CompoundBorder(
                    new LineBorder(isFront ? new Color(217, 119, 6) : new Color(252, 211, 77), 2, true),
                    new EmptyBorder(3, 10, 3, 10)
                ));
                JLabel lblCode = new JLabel(code, SwingConstants.CENTER);
                lblCode.setFont(new Font("Monospaced", Font.BOLD, 13));
                lblCode.setForeground(isFront ? new Color(120, 53, 15) : new Color(30, 41, 59));

                JLabel lblSub = new JLabel(isFront ? "FRONT" : "Idx " + (state.frontIdx + i), SwingConstants.CENTER);
                lblSub.setFont(new Font("SansSerif", Font.BOLD, 9));
                lblSub.setForeground(isFront ? new Color(180, 83, 9) : new Color(148, 163, 184));

                cell.add(lblCode, BorderLayout.CENTER);
                cell.add(lblSub, BorderLayout.SOUTH);
                queueBoxesPanel.add(cell);
            }
        }
        queueBoxesPanel.revalidate();
        queueBoxesPanel.repaint();

        // Update Traversal Order Output
        if (state.visitedOrder.isEmpty()) {
            bfsOrderLabel.setText("(waiting to dequeue G01...)");
            bfsOrderLabel.setForeground(new Color(148, 163, 184));
        } else {
            bfsOrderLabel.setText(String.join(" → ", state.visitedOrder));
            bfsOrderLabel.setForeground(new Color(15, 118, 110));
        }

        // Update 3-Column Trace Table
        tableModel.setRowCount(0);
        for (TraceRow r : state.tableRows) {
            tableModel.addRow(new Object[]{r.dequeued, r.enqueued, r.queueAfter});
        }

        // Repaint Graph
        graphCanvas.repaint();
    }

    private void nextStep() {
        if (currentStep < steps.size() - 1) {
            currentStep++;
            refreshView();
        }
    }

    private void prevStep() {
        if (currentStep > 0) {
            currentStep--;
            refreshView();
        }
    }

    private void resetSimulation() {
        stopAutoPlay();
        currentStep = 0;
        refreshView();
    }

    private void toggleAutoPlay() {
        if (autoTimer != null && autoTimer.isRunning()) {
            stopAutoPlay();
        } else {
            if (currentStep == steps.size() - 1) {
                currentStep = 0;
                refreshView();
            }
            btnAuto.setText("⏸ Pause");
            autoTimer = new javax.swing.Timer(1500, e -> {
                if (currentStep < steps.size() - 1) nextStep();
                else stopAutoPlay();
            });
            autoTimer.start();
        }
    }

    private void stopAutoPlay() {
        if (autoTimer != null) {
            autoTimer.stop();
            autoTimer = null;
        }
        btnAuto.setText("▶ Auto Play");
    }

    // Pause the existing auto-play timer when switching to another tab.
    public void pauseVisualization() { stopAutoPlay(); }

    // =========================================================================
    // 5. CUSTOM JAVA2D GRAPH CANVAS (LEVEL BANDS, EDGES & VERTICES)
    // =========================================================================
    class GraphCanvas extends JPanel {
        GraphCanvas() {
            setBackground(new Color(248, 250, 252));
            setBorder(new LineBorder(new Color(241, 245, 249), 1, true));
        }

        private Node findNode(String id) {
            for (Node n : nodes) if (n.id.equals(id)) return n;
            return null;
        }

        private boolean isEdgeActive(String u, String v, List<String[]> activeEdges) {
            for (String[] pair : activeEdges) {
                if ((pair[0].equals(u) && pair[1].equals(v)) || (pair[0].equals(v) && pair[1].equals(u))) {
                    return true;
                }
            }
            return false;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            // Auto-scale drawing nicely to fit panel size
            double scaleX = getWidth() / 710.0;
            double scaleY = getHeight() / 440.0;
            double scale = Math.min(scaleX, scaleY);
            double offsetX = (getWidth() - 710.0 * scale) / 2.0;
            double offsetY = (getHeight() - 440.0 * scale) / 2.0;
            g2.translate(offsetX, offsetY);
            g2.scale(scale, scale);

            StepState state = steps.get(currentStep);

            // 1. Draw Level Guide Bands
            int[] bandX = {16, 142, 274, 424, 572};
            int[] bandW = {118, 124, 142, 140, 124};
            for (int lvl = 0; lvl < 5; lvl++) {
                g2.setColor(lvl % 2 == 0 ? new Color(241, 245, 249) : new Color(248, 250, 252));
                g2.fillRoundRect(bandX[lvl], 12, bandW[lvl], 416, 12, 12);
                g2.setColor(new Color(100, 116, 139));
                g2.setFont(new Font("SansSerif", Font.BOLD, 11));
                String lbl = "LEVEL " + lvl;
                int tw = g2.getFontMetrics().stringWidth(lbl);
                g2.drawString(lbl, bandX[lvl] + (bandW[lvl] - tw) / 2, 32);
            }

            // 2. Draw Edges & Muted Weight Badges
            for (Edge e : edges) {
                Node n1 = findNode(e.u);
                Node n2 = findNode(e.v);
                boolean active = isEdgeActive(e.u, e.v, state.activeEdges);

                if (active) {
                    g2.setColor(new Color(13, 148, 136));
                    g2.setStroke(new BasicStroke(3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                            10f, new float[]{7f, 4f}, 0f));
                } else {
                    g2.setColor(new Color(203, 213, 225));
                    g2.setStroke(new BasicStroke(2.0f));
                }
                g2.drawLine(n1.x, n1.y, n2.x, n2.y);

                // Weight Pill
                int mx = (n1.x + n2.x) / 2;
                int my = (n1.y + n2.y) / 2;
                g2.setStroke(new BasicStroke(1f));
                g2.setColor(active ? new Color(204, 251, 241) : Color.WHITE);
                g2.fillRoundRect(mx - 13, my - 9, 26, 18, 6, 6);
                g2.setColor(active ? new Color(13, 148, 136) : new Color(226, 232, 240));
                g2.drawRoundRect(mx - 13, my - 9, 26, 18, 6, 6);

                g2.setFont(new Font("Monospaced", active ? Font.BOLD : Font.PLAIN, 10));
                g2.setColor(active ? new Color(15, 118, 110) : new Color(148, 163, 184));
                int ww = g2.getFontMetrics().stringWidth(e.weight);
                g2.drawString(e.weight, mx - ww / 2, my + 4);
            }

            // 3. Draw Vertices
            for (Node n : nodes) {
                boolean isCurrent = n.id.equals(state.activeNode);
                int visitIdx = state.visitedOrder.indexOf(n.id);
                boolean isVisited = (visitIdx != -1) && !isCurrent;
                boolean isQueued = state.inQueue.contains(n.id);

                Color fill = Color.WHITE;
                Color stroke = new Color(203, 213, 225);
                Color codeCol = new Color(15, 23, 42);
                Color nameCol = new Color(71, 85, 105);
                float strokeW = 2.2f;

                if (isCurrent) {
                    fill = new Color(13, 148, 136);
                    stroke = new Color(17, 94, 89);
                    codeCol = Color.WHITE;
                    nameCol = new Color(15, 118, 110);
                    strokeW = 3.0f;

                    // Outer highlight ring
                    g2.setColor(new Color(13, 148, 136, 70));
                    g2.setStroke(new BasicStroke(4f));
                    g2.drawOval(n.x - 32, n.y - 32, 64, 64);
                } else if (isVisited) {
                    fill = new Color(209, 250, 229);
                    stroke = new Color(5, 150, 105);
                    codeCol = new Color(6, 95, 70);
                    nameCol = new Color(4, 120, 87);
                    strokeW = 2.5f;
                } else if (isQueued) {
                    fill = new Color(254, 243, 199);
                    stroke = new Color(217, 119, 6);
                    codeCol = new Color(146, 64, 14);
                    nameCol = new Color(180, 83, 9);
                    strokeW = 2.5f;
                }

                // Circle
                g2.setColor(fill);
                g2.fillOval(n.x - 25, n.y - 25, 50, 50);
                g2.setColor(stroke);
                g2.setStroke(new BasicStroke(strokeW));
                g2.drawOval(n.x - 25, n.y - 25, 50, 50);

                // Node ID
                g2.setFont(new Font("Monospaced", Font.BOLD, 13));
                g2.setColor(codeCol);
                int idW = g2.getFontMetrics().stringWidth(n.id);
                g2.drawString(n.id, n.x - idW / 2, n.y + 5);

                // Location Name Label
                g2.setFont(new Font("SansSerif", (isCurrent || isVisited || isQueued) ? Font.BOLD : Font.PLAIN, 11));
                int nameW = g2.getFontMetrics().stringWidth(n.name);
                g2.setColor(new Color(255, 255, 255, 230));
                g2.fillRoundRect(n.x - nameW / 2 - 5, n.y + 29, nameW + 10, 17, 6, 6);
                g2.setColor(nameCol);
                g2.drawString(n.name, n.x - nameW / 2, n.y + 41);

                // Visit Order Badge (#1, #2...)
                if (visitIdx != -1) {
                    int bx = n.x + 19, by = n.y - 19;
                    g2.setColor(isCurrent ? new Color(17, 94, 89) : new Color(5, 150, 105));
                    g2.fillOval(bx - 11, by - 11, 22, 22);
                    g2.setColor(Color.WHITE);
                    g2.setStroke(new BasicStroke(1.5f));
                    g2.drawOval(bx - 11, by - 11, 22, 22);

                    String badge = "#" + (visitIdx + 1);
                    g2.setFont(new Font("SansSerif", Font.BOLD, 9));
                    int bw = g2.getFontMetrics().stringWidth(badge);
                    g2.drawString(badge, bx - bw / 2, by + 3);
                }
            }

            g2.dispose();
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {}
            JFrame frame = new JFrame("UiTM Kampus Tapah — BFS Traversal");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setContentPane(new BFSVisualizer());
            frame.setSize(1240, 680);
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}
