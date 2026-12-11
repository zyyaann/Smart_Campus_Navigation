import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;

/**
 * One presentation window for the three original classroom visualizers.
 * The algorithm logic lives in BFSVisualizer, DijkstraVisualizer,
 * NoExplanation and the supplied CampusGraph / DijkstraTrace classes.
 * This class handles navigation and shared presentation styling only.
 */
public final class GraphAlgorithmPresentation extends JFrame {
    private static final Color BACKGROUND = new Color(242, 246, 251);
    private static final Color NAVY = new Color(25, 42, 66);
    private static final Color INACTIVE = new Color(87, 105, 127);
    private static final Color ACCENT = new Color(15, 131, 118);
    private static final Color LIGHT = new Color(225, 243, 240);
    private static final String[] KEYS = {"BFS", "DIJKSTRA", "YEN"};

    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final JButton[] tabs = new JButton[3];
    private final JLabel overview = new JLabel();
    private final BFSVisualizer bfs = new BFSVisualizer();
    private final DijkstraVisualizer dijkstra = new DijkstraVisualizer();
    private final NoExplanation yen = new NoExplanation();
    private int currentTab = 0;

    public GraphAlgorithmPresentation() {
        super("CSC508 | Graph Algorithm Presentation Visualizer");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(1020, 660));
        setSize(1460, 850);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());
        getContentPane().setBackground(BACKGROUND);

        add(makeHeader(), BorderLayout.NORTH);
        content.add(bfs, KEYS[0]);
        content.add(dijkstra, KEYS[1]);
        content.add(yen, KEYS[2]);
        add(content, BorderLayout.CENTER);
        add(makeFooter(), BorderLayout.SOUTH);
        setTab(0);

        // Works across the three views without affecting their own Next/Previous controls.
        for (int i = 0; i < KEYS.length; i++) {
            final int tab = i;
            String action = "switch-" + KEYS[i];
            getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                    .put(KeyStroke.getKeyStroke(KeyEvent.VK_1 + i,
                            InputEvent.CTRL_DOWN_MASK), action);
            getRootPane().getActionMap().put(action, new AbstractAction() {
                @Override public void actionPerformed(ActionEvent e) { setTab(tab); }
            });
        }
    }

    private JPanel makeHeader() {
        JPanel header = new JPanel(new BorderLayout(10, 12));
        header.setBackground(Color.WHITE);
        header.setBorder(new CompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(214, 225, 235)),
                new EmptyBorder(13, 22, 14, 22)));

        JPanel identity = new JPanel(new BorderLayout(0, 3));
        identity.setOpaque(false);
        JLabel title = new JLabel("GRAPH ALGORITHM VISUALIZER");
        title.setFont(new Font("SansSerif", Font.BOLD, 21));
        title.setForeground(NAVY);
        identity.add(title, BorderLayout.NORTH);
        JLabel sub = new JLabel("CSC508  •  UiTM Kampus Tapah  •  Presentation mode");
        sub.setFont(new Font("SansSerif", Font.PLAIN, 12));
        sub.setForeground(INACTIVE);
        identity.add(sub, BorderLayout.SOUTH);
        header.add(identity, BorderLayout.WEST);

        JPanel navigation = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 5));
        navigation.setOpaque(false);
        String[] names = {"01  BFS", "02  DIJKSTRA", "03  YEN'S ALGORITHM"};
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            JButton tab = new JButton(names[i]);
            tab.setFont(new Font("SansSerif", Font.BOLD, 13));
            tab.setFocusPainted(false);
            tab.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            tab.setBorder(new CompoundBorder(new LineBorder(new Color(211, 222, 233), 1, true),
                    new EmptyBorder(10, 17, 10, 17)));
            tab.addActionListener(e -> setTab(idx));
            tabs[i] = tab;
            navigation.add(tab);
        }
        header.add(navigation, BorderLayout.EAST);
        return header;
    }

    private JPanel makeFooter() {
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(Color.WHITE);
        footer.setBorder(new CompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(214, 225, 235)),
                new EmptyBorder(7, 22, 7, 22)));
        overview.setFont(new Font("SansSerif", Font.PLAIN, 12));
        overview.setForeground(INACTIVE);
        footer.add(overview, BorderLayout.WEST);
        JLabel hint = new JLabel("Switch: Ctrl + 1 / 2 / 3");
        hint.setFont(new Font("SansSerif", Font.PLAIN, 12));
        hint.setForeground(INACTIVE);
        footer.add(hint, BorderLayout.EAST);
        return footer;
    }

    private void setTab(int index) {
        if (index < 0 || index >= KEYS.length) return;
        // Auto-players never run invisibly after switching algorithm tabs.
        if (currentTab == 0 && index != 0) bfs.pauseVisualization();
        if (currentTab == 1 && index != 1) dijkstra.pauseVisualization();
        currentTab = index;
        cards.show(content, KEYS[index]);
        for (int i = 0; i < tabs.length; i++) {
            boolean selected = (i == index);
            tabs[i].setBackground(selected ? ACCENT : Color.WHITE);
            tabs[i].setForeground(selected ? Color.WHITE : NAVY);
            tabs[i].setBorder(new CompoundBorder(
                    new LineBorder(selected ? ACCENT : new Color(211, 222, 233), 1, true),
                    new EmptyBorder(10, 17, 10, 17)));
        }
        String[] details = {
                "BFS · Level-by-level traversal · FIFO queue and trace table",
                "Dijkstra · Minimum-weight path · Live dist[], previous[] and visited[]",
                "Yen · K-shortest simple paths · Route candidates and ranked examples"
        };
        overview.setText(details[index]);
        content.revalidate();
        content.repaint();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
            catch (Exception ignored) { }
            new GraphAlgorithmPresentation().setVisible(true);
        });
    }
}
