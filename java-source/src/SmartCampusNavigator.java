import javax.swing.*;
import javax.swing.border.*;
import javax.swing.event.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * SMART CAMPUS NAVIGATION AND ROUTE PLANNER USING GRAPH
 * Full CSC508 demonstration application, Java Swing + custom graph algorithms.
 * No external dependencies, maps API, network, GPS, or databases required.
 */
public final class SmartCampusNavigator {
    private static final Color NAVY = new Color(30, 50, 76);
    private static final Color TEXT = new Color(46, 68, 91);
    private static final Color MUTED = new Color(114, 130, 145);
    private static final Color BLUE = new Color(22, 100, 213);
    private static final Color BORDER = new Color(225, 232, 239);
    private static final Color BACK = new Color(242, 246, 250);
    private static final Color TEAL = new Color(20, 151, 127);
    private static final Font NORMAL = new Font("SansSerif", Font.PLAIN, 13);
    private static final Font BOLD = new Font("SansSerif", Font.BOLD, 13);

    private final CampusGraph graph;
    private JFrame frame;
    private JPanel mainBody;
    private JComponent sidebar;
    private JButton sidebarToggle;
    private boolean sidebarVisible = true;
    private CampusMapPanel map;
    private JComboBox<CampusLocation> startBox, finishBox;
    private DefaultListModel<CampusLocation> locationModel;
    private JList<CampusLocation> locationList;
    private JTextField searchBox;
    private JLabel routeHeading, routeDetail, routeTime, graphStats, zoomText, interactionHelp;
    private JCheckBox edgesCheck, weightsCheck, junctionCheck;
    private boolean settingCombos;
    private boolean addLocationMode;
    private int from = -1, to = -1;
    private RouteResult currentRoute;
    // Ranked alternatives are recomputed only when endpoints or edge weights change.
    private static final int ROUTE_LIMIT = 8;
    private RouteResult[] routeChoices = new RouteResult[0];
    private int selectedRouteIndex = -1;
    private JPanel routeOptionsPanel;
    private JLabel optionsIntro;


    public SmartCampusNavigator(CampusGraph data) { this.graph = data; }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            SmartCampusNavigator app=new SmartCampusNavigator(CampusGraph.sampleCampus());
            app.launch();
            String screenshot=null, demo=null, clickDemo=null; boolean showGraph=false;
            for(String arg:args) {
                if(arg.startsWith("--screenshot=")) screenshot=arg.substring(13);
                if(arg.startsWith("--demo-route=")) demo=arg.substring(13);
                if(arg.startsWith("--simulate-clicks=")) clickDemo=arg.substring(18);
                if(arg.equals("--graph-overlay")) showGraph=true;
            }
            if(showGraph) {
                app.edgesCheck.setSelected(true);
                app.weightsCheck.setSelected(true);
                app.junctionCheck.setSelected(true);
                app.map.setGraphVisible(true);
                app.map.setWeightsVisible(true);
                app.map.setJunctionsVisible(true);
            }
            if(demo!=null) {
                String[] pair=demo.split(":");
                if(pair.length==2) {
                    int a=app.findCode(pair[0]), b=app.findCode(pair[1]);
                    if(a>=0&&b>=0) app.setRoute(a,b);
                }
            }
            if(clickDemo!=null) {
                String[] pair=clickDemo.split(":");
                if(pair.length==2) {
                    int a=app.findCode(pair[0]),b=app.findCode(pair[1]);
                    if(a>=0 && b>=0) SwingUtilities.invokeLater(() -> {
                        app.simulateMapClick(a);
                        app.simulateMapClick(b);
                        if(app.currentRoute==null || !app.currentRoute.reachable ||
                           app.from!=a || app.to!=b)
                            throw new AssertionError("Map click selection did not calculate the route");
                        System.out.println("PASS: two map pin clicks selected " + pair[0] + " and " + pair[1] +
                                ", Dijkstra returned " + app.currentRoute.totalMinutes + " min");
                    });
                }
            }
            if(screenshot!=null) {
                final String filename=screenshot;
                Timer capture=new Timer(1100, e -> {
                    try {
                        BufferedImage image = new BufferedImage(app.frame.getWidth(), app.frame.getHeight(), BufferedImage.TYPE_INT_RGB);
                        Graphics2D g=image.createGraphics();
                        app.frame.paintAll(g);g.dispose();
                        ImageIO.write(image,"png",new File(filename));
                        System.out.println("Screenshot written: "+filename);
                    } catch(Exception ex) { ex.printStackTrace(); }
                    app.frame.dispose();
                    System.exit(0);
                });
                capture.setRepeats(false);capture.start();
            }
        });
    }

    /** Sends real press/release mouse events to the same listener users click. */
    private void simulateMapClick(int index) {
        Point p = map.screenPointOf(index);
        long now = System.currentTimeMillis();
        map.dispatchEvent(new MouseEvent(map,MouseEvent.MOUSE_PRESSED,now,0,p.x,p.y,1,false,MouseEvent.BUTTON1));
        map.dispatchEvent(new MouseEvent(map,MouseEvent.MOUSE_RELEASED,now+30,0,p.x,p.y,1,false,MouseEvent.BUTTON1));
    }

    private void launch() {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
        catch(Exception ignored) { }
        UIManager.put("Label.font", NORMAL);
        frame = new JFrame("Smart Campus Navigation & Route Planner | CSC508 Graph Project");
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        frame.setSize(1600, 968);
        frame.setMinimumSize(new Dimension(1030, 670));
        frame.setLocationRelativeTo(null);
        frame.getContentPane().setLayout(new BorderLayout());
        frame.getContentPane().setBackground(BACK);
        frame.add(makeHeader(),BorderLayout.NORTH);
        mainBody=new JPanel(new BorderLayout(14,0));
        mainBody.setBackground(BACK);
        mainBody.setBorder(new EmptyBorder(14,14,14,14));
        sidebar=makeSidebar();
        mainBody.add(sidebar,BorderLayout.WEST);
        mainBody.add(makeMapArea(),BorderLayout.CENTER);
        frame.add(mainBody,BorderLayout.CENTER);

        // Ctrl+B also toggles the sidebar, even while interacting with the map.
        frame.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(
                KeyStroke.getKeyStroke(KeyEvent.VK_B, InputEvent.CTRL_DOWN_MASK), "toggleSidebar");
        frame.getRootPane().getActionMap().put("toggleSidebar", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) { toggleSidebar(); }
        });
        refreshDestinations();
        frame.setVisible(true);
        SwingUtilities.invokeLater(() -> map.fit());
    }

    private JComponent makeHeader() {
        JPanel header=new JPanel(new BorderLayout());
        header.setBackground(Color.WHITE);
        header.setBorder(new CompoundBorder(new MatteBorder(0,0,1,0,BORDER),new EmptyBorder(13,21,13,25)));
        JPanel title=new JPanel();title.setOpaque(false);title.setLayout(new BoxLayout(title,BoxLayout.X_AXIS));
        JLabel logo=new JLabel("H",SwingConstants.CENTER);
        logo.setOpaque(true);logo.setBackground(NAVY);logo.setForeground(Color.WHITE);
        logo.setFont(new Font("SansSerif",Font.BOLD,27));logo.setPreferredSize(new Dimension(49,49));logo.setMaximumSize(new Dimension(49,49));
        title.add(logo);title.add(Box.createHorizontalStrut(13));
        JPanel text=new JPanel();text.setOpaque(false);text.setLayout(new BoxLayout(text,BoxLayout.Y_AXIS));
        JLabel big=label("SMART CAMPUS NAVIGATION",22,NAVY,true);
        JLabel subtitle=label("UiTM Kampus Tapah  /  Interactive Graph & Shortest Route Planner",12,MUTED,false);
        text.add(big);text.add(Box.createVerticalStrut(4));text.add(subtitle);title.add(text);
        header.add(title,BorderLayout.WEST);
        JLabel flag=label("  CSC508  |  GRAPH DEMONSTRATION  ",12,new Color(13,126,102),true);
        flag.setOpaque(true);flag.setBackground(new Color(228,246,240));flag.setBorder(new EmptyBorder(11,12,11,12));
        JPanel right=new JPanel(new FlowLayout(FlowLayout.RIGHT,10,7));
        right.setOpaque(false);
        sidebarToggle=button("Hide sidebar",false);
        sidebarToggle.setToolTipText("Hide or show the navigation panel (Ctrl+B)");
        sidebarToggle.setPreferredSize(new Dimension(126,39));
        sidebarToggle.addActionListener(e -> toggleSidebar());
        right.add(sidebarToggle);
        right.add(flag);
        header.add(right,BorderLayout.EAST);
        return header;
    }

    /** Show/hide the left navigation panel so the map can use the full window. */
    private void toggleSidebar() {
        if(sidebar==null || mainBody==null) return;
        sidebarVisible=!sidebarVisible;
        sidebar.setVisible(sidebarVisible);
        sidebarToggle.setText(sidebarVisible ? "Hide sidebar" : "Show sidebar");
        sidebarToggle.setToolTipText((sidebarVisible ? "Hide" : "Show") +
                " the navigation panel (Ctrl+B)");
        mainBody.revalidate();
        mainBody.repaint();
        // Refit after BorderLayout has given the map its new size.
        SwingUtilities.invokeLater(() -> {
            if(map!=null && map.getWidth()>0 && map.getHeight()>0) map.fit();
        });
    }

    private JComponent makeSidebar() {
        // A single vertical scroll pane holds ALL sections. The old BorderLayout
        // placed tools outside the scroll area, so they disappeared on laptops.
        JPanel sections = new JPanel(new GridBagLayout());
        sections.setBackground(BACK);
        sections.setBorder(new EmptyBorder(0, 0, 6, 4));
        int row = 0;

        JPanel planner=card();
        planner.setLayout(new BoxLayout(planner,BoxLayout.Y_AXIS));
        heading(planner,"01  PLAN YOUR JOURNEY","Click two map pins or use the selectors");
        planner.add(Box.createVerticalStrut(13));
        planner.add(label("STARTING POINT",11,MUTED,true));
        planner.add(Box.createVerticalStrut(5));
        startBox=makeDestinationCombo(); planner.add(startBox);
        planner.add(Box.createVerticalStrut(10));
        planner.add(label("DESTINATION",11,MUTED,true));
        planner.add(Box.createVerticalStrut(5));
        finishBox=makeDestinationCombo(); planner.add(finishBox);
        planner.add(Box.createVerticalStrut(12));
        JButton compare=button("FIND & COMPARE ROUTES",true);
        compare.setAlignmentX(Component.LEFT_ALIGNMENT);
        compare.addActionListener(e -> routeFromCombos());
        planner.add(compare);
        planner.add(Box.createVerticalStrut(9));
        JPanel actions=new JPanel(new GridLayout(1,2,8,0)); actions.setOpaque(false);
        JButton swap=button("Swap",false);
        swap.addActionListener(e -> { if(from>=0 && to>=0) setRoute(to,from); });
        JButton clear=button("Clear",false);
        clear.addActionListener(e -> clearRoute());
        actions.add(swap); actions.add(clear);
        actions.setMaximumSize(new Dimension(Integer.MAX_VALUE,39));
        planner.add(actions);
        addSidebarCard(sections,planner,row++);

        JPanel choices=card();
        choices.setLayout(new BoxLayout(choices,BoxLayout.Y_AXIS));
        heading(choices,"02  AVAILABLE ROUTES","Choose a coloured route in the map key");
        choices.add(Box.createVerticalStrut(11));
        optionsIntro=label("Select two places to see route options.",12,MUTED,false);
        choices.add(optionsIntro);
        choices.add(Box.createVerticalStrut(9));
        routeOptionsPanel=new JPanel();
        routeOptionsPanel.setOpaque(false);
        routeOptionsPanel.setLayout(new BoxLayout(routeOptionsPanel,BoxLayout.Y_AXIS));
        routeOptionsPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        choices.add(routeOptionsPanel);
        choices.add(Box.createVerticalStrut(7));
        JLabel note=label("Up to 8 shortest loop-free routes. Click a coloured line on the map or a card here.",10,MUTED,false);
        choices.add(note);
        addSidebarCard(sections,choices,row++);

        JPanel explore=card(); explore.setLayout(new BorderLayout(0,8));
        JPanel explorerHeading=new JPanel(); explorerHeading.setOpaque(false);
        explorerHeading.setLayout(new BoxLayout(explorerHeading,BoxLayout.Y_AXIS));
        heading(explorerHeading,"03  CAMPUS PLACES","Search or select a place from the directory");
        explorerHeading.add(Box.createVerticalStrut(10));
        searchBox=new JTextField();
        searchBox.setFont(NORMAL); searchBox.setToolTipText("Search by building name or category");
        searchBox.setBorder(new CompoundBorder(new LineBorder(BORDER,1,true),new EmptyBorder(8,10,8,10)));
        searchBox.setMaximumSize(new Dimension(Integer.MAX_VALUE,39));
        explorerHeading.add(searchBox);
        explore.add(explorerHeading,BorderLayout.NORTH);
        locationModel=new DefaultListModel<>();
        locationList=new JList<>(locationModel);
        locationList.setFixedCellHeight(38);
        locationList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        locationList.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list,Object value,int index,boolean selected,boolean focus) {
                JLabel line=(JLabel)super.getListCellRendererComponent(list,value,index,selected,focus);
                CampusLocation item=(CampusLocation)value;
                line.setText("  " + item.code + "   " + item.name);
                line.setFont(new Font("SansSerif",Font.BOLD,12));
                line.setForeground(selected ? BLUE : NAVY);
                line.setBackground(selected ? new Color(232,241,253):Color.WHITE);
                line.setBorder(new EmptyBorder(5,5,5,5));
                return line;
            }
        });
        locationList.addListSelectionListener(e -> {
            if(!e.getValueIsAdjusting() && locationList.getSelectedValue()!=null) {
                CampusLocation loc=locationList.getSelectedValue();
                int id=graphIndexOf(loc);
                if(id>=0) mapClick(id);
            }
        });
        JScrollPane listScroll=new JScrollPane(locationList);
        listScroll.setBorder(new LineBorder(BORDER,1,true));
        listScroll.setPreferredSize(new Dimension(250,177));
        listScroll.getVerticalScrollBar().setUnitIncrement(19);
        explore.add(listScroll,BorderLayout.CENTER);
        graphStats=label("",11,MUTED,false);
        explore.add(graphStats,BorderLayout.SOUTH);
        searchBox.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { filterList(); }
            public void removeUpdate(DocumentEvent e) { filterList(); }
            public void changedUpdate(DocumentEvent e) { filterList(); }
        });
        addSidebarCard(sections,explore,row++);

        JPanel tools=card(); tools.setLayout(new BorderLayout(0,12));
        JPanel labels=new JPanel(); labels.setOpaque(false);
        labels.setLayout(new BoxLayout(labels,BoxLayout.Y_AXIS));
        heading(labels,"04  GRAPH OPERATIONS","CSC508 algorithms and adjacency matrix");
        tools.add(labels,BorderLayout.NORTH);
        JPanel operations=new JPanel(new GridLayout(3,2,8,8)); operations.setOpaque(false);
        JButton bfs=button("BFS traversal",false); bfs.addActionListener(e -> showBFS());
        JButton matrix=button("Adjacency matrix",false); matrix.addActionListener(e -> showMatrix());
        JButton vertex=button("+ Add vertex",false); vertex.addActionListener(e -> beginAddVertex());
        JButton edge=button("+ Add edge",false); edge.addActionListener(e -> addEdgeDialog());
        JButton graphInfo=button("Graph details",false); graphInfo.addActionListener(e -> showGraphInfo());
        JButton reset=button("Reset sample",false); reset.addActionListener(e -> resetData());
        operations.add(bfs); operations.add(matrix); operations.add(vertex);
        operations.add(edge); operations.add(graphInfo); operations.add(reset);
        tools.add(operations,BorderLayout.CENTER);
        addSidebarCard(sections,tools,row++);

        GridBagConstraints spacer=new GridBagConstraints();
        spacer.gridx=0;spacer.gridy=row;spacer.weightx=1;spacer.weighty=1;
        spacer.fill=GridBagConstraints.BOTH;
        sections.add(Box.createVerticalGlue(),spacer);

        JScrollPane scroll=new JScrollPane(sections,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setPreferredSize(new Dimension(362,500));
        scroll.setMinimumSize(new Dimension(319,300));
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        scroll.getVerticalScrollBar().setBlockIncrement(130);
        scroll.getViewport().setBackground(BACK);
        return scroll;
    }

    private static void addSidebarCard(JPanel target, JComponent card, int row) {
        GridBagConstraints c=new GridBagConstraints();
        c.gridx=0;c.gridy=row;c.weightx=1;c.weighty=0;
        c.fill=GridBagConstraints.HORIZONTAL;
        c.insets=new Insets(0,0,12,0);
        target.add(card,c);
    }

    private JComponent makeMapArea() {
        JPanel wrapper=new JPanel(new BorderLayout());
        wrapper.setBackground(Color.WHITE);
        wrapper.setBorder(new LineBorder(BORDER,1,true));
        JPanel toolbar=new JPanel(new BorderLayout());
        toolbar.setBackground(Color.WHITE);
        toolbar.setBorder(new CompoundBorder(new MatteBorder(0,0,1,0,BORDER),new EmptyBorder(9,13,9,12)));
        JPanel left=new JPanel();left.setOpaque(false);left.setLayout(new BoxLayout(left,BoxLayout.Y_AXIS));
        left.add(label("CAMPUS OVERVIEW",14,NAVY,true));
        left.add(label("18 destinations  /  paths connect through walking junctions",11,MUTED,false));
        toolbar.add(left,BorderLayout.NORTH);
        JPanel controls=new JPanel(new FlowLayout(FlowLayout.RIGHT,7,2));controls.setOpaque(false);
        edgesCheck=checkbox("Graph edges");weightsCheck=checkbox("Weights");junctionCheck=checkbox("Junctions");
        edgesCheck.addActionListener(e -> map.setGraphVisible(edgesCheck.isSelected()));
        weightsCheck.addActionListener(e -> map.setWeightsVisible(weightsCheck.isSelected()));
        junctionCheck.addActionListener(e -> map.setJunctionsVisible(junctionCheck.isSelected()));
        controls.add(edgesCheck);controls.add(weightsCheck);controls.add(junctionCheck);
        JButton minus=button("-",false);minus.addActionListener(e -> map.zoomAtCenter(1/1.18));
        JButton plus=button("+",false);plus.addActionListener(e -> map.zoomAtCenter(1.18));
        JButton fit=button("Fit",false);fit.addActionListener(e -> map.fit());
        zoomText=label("100%",12,NAVY,true);
        zoomText.setHorizontalAlignment(SwingConstants.CENTER);
        zoomText.setPreferredSize(new Dimension(46,28));
        controls.add(minus);controls.add(zoomText);controls.add(plus);controls.add(fit);
        toolbar.add(controls,BorderLayout.SOUTH);
        wrapper.add(toolbar,BorderLayout.NORTH);

        map=new CampusMapPanel(graph,this::mapClick,this::completePlacement,this::showZoom);
        map.setRoutePickListener(this::selectRoute);
        wrapper.add(map,BorderLayout.CENTER);
        JPanel footer=new JPanel(new BorderLayout());footer.setBackground(Color.WHITE);
        footer.setBorder(new CompoundBorder(new MatteBorder(1,0,0,0,BORDER),new EmptyBorder(13,17,13,16)));
        JPanel summary=new JPanel();summary.setOpaque(false);summary.setLayout(new BoxLayout(summary,BoxLayout.Y_AXIS));
        routeHeading=label("Ready to explore UiTM Kampus Tapah",16,NAVY,true);
        routeDetail=label("Click the first building pin to select a starting point, then click a second pin.",12,MUTED,false);
        interactionHelp=label("SCROLL TO ZOOM   /   DRAG TO PAN   /   CLICK TWO PINS   /   SELECT A ROUTE FROM THE MAP KEY",10,MUTED,true);
        summary.add(routeHeading);summary.add(Box.createVerticalStrut(4));summary.add(routeDetail);
        summary.add(Box.createVerticalStrut(6));summary.add(interactionHelp);
        footer.add(summary,BorderLayout.CENTER);
        JPanel pill=new JPanel(new BorderLayout());pill.setOpaque(true);pill.setBackground(new Color(232,244,252));
        pill.setBorder(new EmptyBorder(12,18,12,18));
        routeTime=label("-- min",22,BLUE,true);
        pill.add(routeTime,BorderLayout.CENTER);footer.add(pill,BorderLayout.EAST);
        wrapper.add(footer,BorderLayout.SOUTH);
        return wrapper;
    }

    private JComboBox<CampusLocation> makeDestinationCombo() {
        JComboBox<CampusLocation> combo=new JComboBox<>();
        combo.setFont(NORMAL);
        combo.setMaximumSize(new Dimension(Integer.MAX_VALUE,36));
        combo.setPreferredSize(new Dimension(250,36));
        combo.setAlignmentX(Component.LEFT_ALIGNMENT);
        combo.addActionListener(e -> {
            if(!settingCombos) {
                from=startBox!=null && startBox.getSelectedItem()!=null ? graphIndexOf((CampusLocation)startBox.getSelectedItem()) : -1;
                to=finishBox!=null && finishBox.getSelectedItem()!=null ? graphIndexOf((CampusLocation)finishBox.getSelectedItem()) : -1;
                if(map!=null) {
                    map.clearRouteOptions();
                    map.setSelections(from,to,new int[0]);
                }
                currentRoute=null;
                routeChoices=new RouteResult[0];
                selectedRouteIndex=-1;
                refreshRouteCards();
                if(routeHeading!=null) {
                    routeHeading.setText("Select Find Shortest Route");
                    routeDetail.setText("Chosen endpoints are ready. The path will be calculated by Dijkstra.");
                    routeTime.setText("-- min");
                }
            }
        });
        return combo;
    }
    private int graphIndexOf(CampusLocation c) {
        if(c==null) return -1;
        for(int i=0;i<graph.size();i++) if(graph.vertex(i)==c) return i;
        return -1;
    }
    private int findCode(String code) {
        for(int i=0;i<graph.size();i++) if(graph.vertex(i).code.equalsIgnoreCase(code)) return i;
        return -1;
    }
    private void refreshDestinations() {
        settingCombos=true;
        startBox.removeAllItems();finishBox.removeAllItems();
        for(int i=0;i<graph.size();i++) if(graph.vertex(i).destination) {
            startBox.addItem(graph.vertex(i));finishBox.addItem(graph.vertex(i));
        }
        startBox.setSelectedItem(null);finishBox.setSelectedItem(null);
        settingCombos=false;
        filterList();
        graphStats.setText(graph.size()+" vertices  |  "+graph.countEdges()+" edges");
        routeChoices=new RouteResult[0];
        selectedRouteIndex=-1;
        if(map!=null) map.clearRouteOptions();
        refreshRouteCards();
    }
    private void filterList() {
        if(locationModel==null || searchBox==null) return;
        String key=searchBox.getText().trim().toLowerCase();
        locationModel.clear();
        for(int i=0;i<graph.size();i++) {
            CampusLocation c=graph.vertex(i);
            if(c.destination && (key.isEmpty() || c.code.toLowerCase().contains(key) ||
                    c.name.toLowerCase().contains(key) || c.category.toLowerCase().contains(key)))
                locationModel.addElement(c);
        }
    }
    private void mapClick(int index) {
        if(addLocationMode) return;
        if(from < 0 || to >= 0) {
            from=index; to=-1;currentRoute=null;
            routeChoices=new RouteResult[0];selectedRouteIndex=-1;
            refreshRouteCards();
            map.clearRouteOptions();
            map.setSelections(from,-1,null);
            routeHeading.setText("Start: " + graph.vertex(index).name);
            routeDetail.setText("Now click another location to compare routes.");
            routeTime.setText("-- min");
        } else {
            setRoute(from,index);
        }
        updateCombos();
    }
    private void updateCombos() {
        settingCombos=true;
        startBox.setSelectedItem(from<0?null:graph.vertex(from));
        finishBox.setSelectedItem(to<0?null:graph.vertex(to));
        settingCombos=false;
    }
    private void routeFromCombos() {
        int a=graphIndexOf((CampusLocation)startBox.getSelectedItem());
        int b=graphIndexOf((CampusLocation)finishBox.getSelectedItem());
        if(a<0||b<0) {
            JOptionPane.showMessageDialog(frame,"Choose both a starting location and a destination.","Choose locations",JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        setRoute(a,b);
    }
    /** Recompute ranked route options and automatically select the best. */
    private void setRoute(int a,int b) {
        from=a;to=b;
        routeChoices=graph.alternativePaths(a,b,ROUTE_LIMIT);
        selectedRouteIndex=-1;
        if(routeChoices.length>0) {
            selectRoute(0);
        } else {
            currentRoute=null;
            map.clearRouteOptions();
            map.setSelections(a,b,new int[0]);
            routeHeading.setText("No connected walking route found");
            routeDetail.setText("Try adding an edge to connect this location.");
            routeTime.setText("No route");
        }
        refreshRouteCards();
        updateCombos();
    }

    /** Choosing a route changes the map's highlighted path, not the graph. */
    private void selectRoute(int index) {
        if(index<0 || index>=routeChoices.length) return;
        selectedRouteIndex=index;
        currentRoute=routeChoices[index];
        map.setSelections(from,to,currentRoute.path);
        map.setRouteOptions(routeChoices, index);
        String shortName=(index==0 ? "Recommended shortest" : "Alternative " + (index+1));
        routeHeading.setText(shortName + " route");
        int extra=currentRoute.totalMinutes-routeChoices[0].totalMinutes;
        routeDetail.setText(graph.vertex(from).name+"  to  "+graph.vertex(to).name+
                "   |   "+currentRoute.path.length+" vertices"+
                "   |   "+(extra==0?"best time":"+"+extra+" min vs shortest"));
        routeTime.setText(currentRoute.totalMinutes+" min");
        routeDetail.setToolTipText(makeRouteText(currentRoute));
        refreshRouteCards();
    }

    /** Scrollable cards showing up to eight distinct, simple paths by total time. */
    private void refreshRouteCards() {
        if(routeOptionsPanel==null || optionsIntro==null) return;
        routeOptionsPanel.removeAll();
        if(routeChoices.length==0) {
            optionsIntro.setText(from>=0&&to>=0 ?
                    "No route found. Connect the places first." :
                    "Choose two places to compare routes.");
        } else {
            optionsIntro.setText(routeChoices.length+" routes ranked by walking time");
            for(int i=0;i<routeChoices.length;i++) {
                RouteResult r=routeChoices[i];
                int delta=r.totalMinutes-routeChoices[0].totalMinutes;
                String badge = i==0 ? "RECOMMENDED - SHORTEST" :
                        (delta==0 ? "SAME TIME AS SHORTEST" : "+"+delta+" min vs shortest");
                String via=routePlacesSummary(r);
                String markup="<html><div style='padding:3px 2px'>"+
                        "<b>ROUTE "+(i+1)+" &nbsp; | &nbsp; "+r.totalMinutes+" min</b>"+
                        "<br><font size='-2'>"+badge+"</font>"+
                        "<br><font size='-2'>"+escapeHtml(via)+"</font></div></html>";
                JButton pick=new JButton(markup);
                final Color routeColor=CampusMapPanel.routeColor(i);
                final int number=i+1;
                pick.setIcon(new Icon() {
                    public int getIconWidth(){return 23;}
                    public int getIconHeight(){return 29;}
                    public void paintIcon(Component component,Graphics gr,int x,int y){
                        Graphics2D g=(Graphics2D)gr.create();
                        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                        g.setColor(routeColor);g.fillRoundRect(x,y+3,19,23,8,8);
                        g.setColor(Color.WHITE);g.setFont(new Font("SansSerif",Font.BOLD,11));
                        String n=""+number;
                        g.drawString(n,x+6,y+19);g.dispose();
                    }
                });
                pick.setIconTextGap(9);
                pick.setToolTipText(makeRouteText(r));
                pick.setFont(new Font("SansSerif",Font.PLAIN,12));
                pick.setHorizontalAlignment(SwingConstants.LEFT);
                pick.setFocusable(false);
                pick.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                boolean chosen=i==selectedRouteIndex;
                pick.setOpaque(true);
                pick.setForeground(chosen ? new Color(12,70,140) : NAVY);
                pick.setBackground(chosen ? new Color(220,237,255) : Color.WHITE);
                pick.setBorder(new CompoundBorder(new LineBorder(chosen?routeColor:BORDER,chosen?2:1,true),
                        new EmptyBorder(7,10,7,10)));
                pick.setAlignmentX(Component.LEFT_ALIGNMENT);
                pick.setMaximumSize(new Dimension(Integer.MAX_VALUE,83));
                final int routeIndex=i;
                pick.addActionListener(e -> selectRoute(routeIndex));
                routeOptionsPanel.add(pick);
                routeOptionsPanel.add(Box.createVerticalStrut(7));
            }
        }
        routeOptionsPanel.revalidate();
        routeOptionsPanel.repaint();
    }

    private String routePlacesSummary(RouteResult result) {
        StringBuilder names=new StringBuilder();
        int stops=0;
        for(int i=1;i<result.path.length-1;i++) {
            CampusLocation place=graph.vertex(result.path[i]);
            if(!place.destination) continue;
            if(stops<2) {
                if(stops>0) names.append(" > ");
                names.append(place.name);
            }
            stops++;
        }
        if(stops==0) return (result.path.length-1)+" pathway segments";
        if(stops>2) names.append(" + ").append(stops-2).append(" more");
        return "Via "+names;
    }

    private static String escapeHtml(String s) {
        return s.replace("&","&amp;").replace("<","&lt;")
                .replace(">","&gt;").replace("\"","&quot;");
    }
    private String makeRouteText(RouteResult result) {
        StringBuilder s=new StringBuilder("PATH: ");
        int count=0;
        for(int i=0;i<result.path.length;i++) {
            CampusLocation v=graph.vertex(result.path[i]);
            if(!v.destination) continue;
            if(count>0) s.append("  >  ");
            s.append(v.name);count++;
        }
        s.append("    |    ").append(result.path.length-1)
         .append(" pathway segments, ").append(result.totalMinutes)
         .append(" total minutes");
        String text=s.toString();
        return text.length() < 190 ? text : text.substring(0,187) + "...";
    }
    private void clearRoute() {
        from=-1;to=-1;currentRoute=null;
        routeChoices=new RouteResult[0];selectedRouteIndex=-1;
        refreshRouteCards();
        map.clearRouteOptions();
        map.setSelections(-1,-1,null);
        routeHeading.setText("Ready to explore UiTM Kampus Tapah");
        routeDetail.setText("Click the first building pin to select a starting point, then click a second pin.");
        routeTime.setText("-- min");updateCombos();
        if(addLocationMode) { addLocationMode=false;map.setPlacementMode(false); }
    }
    private void showBFS() {
        int starting=from;
        if(starting<0) starting=graphIndexOf((CampusLocation)startBox.getSelectedItem());
        if(starting<0) { JOptionPane.showMessageDialog(frame,"Choose a starting location first.","BFS traversal",JOptionPane.INFORMATION_MESSAGE);return; }
        int[] order=graph.breadthFirstSearch(starting);
        map.highlightBFS(order);
        StringBuilder s=new StringBuilder();
        s.append("BREADTH-FIRST SEARCH (BFS)\n");
        s.append("Starting vertex: ").append(graph.vertex(starting)).append("\n");
        s.append("Total reached: ").append(order.length).append(" of ").append(graph.size()).append(" vertices\n\n");
        s.append("Complete traversal order (including walkway junctions):\n");
        for(int i=0;i<order.length;i++) {
            CampusLocation v=graph.vertex(order[i]);
            s.append(String.format("%02d. %-5s  %s%n",i+1,v.code,v.name));
        }
        s.append("\nAlgorithm: queue-based BFS, traversing vertices level by level.\n");
        s.append("Blue shortest-path lines are cleared; orange circles show reached vertices.");
        JTextArea area=textArea(s.toString());
        JScrollPane scroll=new JScrollPane(area);scroll.setPreferredSize(new Dimension(580,460));
        JOptionPane.showMessageDialog(frame,scroll,"Graph traversal  |  BFS",JOptionPane.INFORMATION_MESSAGE);
        map.setSelections(from,to,currentRoute!=null&&currentRoute.reachable?currentRoute.path:null);
    }
    private void showMatrix() {
        final int count=graph.size();
        String[] cols=new String[count+1];cols[0]="Vertex";
        for(int i=0;i<count;i++) cols[i+1]=graph.vertex(i).code;
        Object[][] cells=new Object[count][count+1];
        for(int i=0;i<count;i++) {
            cells[i][0]=graph.vertex(i).code;
            for(int j=0;j<count;j++) cells[i][j+1]=graph.weight(i,j);
        }
        JTable table=new JTable(new DefaultTableModel(cells,cols) {
            @Override public boolean isCellEditable(int r,int c) { return false; }
        });
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.setRowHeight(27);
        table.setFont(new Font("Monospaced",Font.PLAIN,12));
        table.getTableHeader().setFont(BOLD);
        table.setGridColor(new Color(219,227,235));
        for(int c=0;c<=count;c++) table.getColumnModel().getColumn(c).setPreferredWidth(c==0?82:55);
        table.setDefaultRenderer(Object.class,new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t,Object value,boolean selected,boolean focus,int r,int c) {
                JLabel lbl=(JLabel)super.getTableCellRendererComponent(t,value,selected,focus,r,c);
                lbl.setHorizontalAlignment(SwingConstants.CENTER);
                lbl.setBackground(c==0?new Color(231,239,249):
                        (c>0 && value instanceof Integer && ((Integer)value)>0) ? new Color(229,246,241) : Color.WHITE);
                lbl.setForeground(c==0?NAVY:TEXT);
                return lbl;
            }
        });
        JScrollPane scroll=new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(870,520));
        JPanel body=new JPanel(new BorderLayout(0,8));body.setBackground(Color.WHITE);
        body.add(label("0 = no direct pathway; positive number = walking time in minutes. Matrix is symmetric.",12,MUTED,false),BorderLayout.NORTH);
        body.add(scroll,BorderLayout.CENTER);
        JOptionPane.showMessageDialog(frame,body,"Weighted adjacency matrix ("+count+" × "+count+")",JOptionPane.PLAIN_MESSAGE);
    }
    private void showGraphInfo() {
        String summary="GRAPH DATA STRUCTURE\n\n"+
          "Representation: 60 × 60 adjacency matrix (active subset displayed)\n"+
          "Type: weighted, undirected graph\n"+
          "Vertices: " + graph.size() + " (destinations + walkway junctions)\n"+
          "Edges: " + graph.countEdges() + " bidirectional paths\n"+
          "Weight: illustrative walking time (whole minutes)\n\n"+
          "Dijkstra: array-based, O(V²); finds the shortest route.\n"+
          "Yen: ranks up to 8 loop-free paths using repeated Dijkstra runs.\n"+
          "BFS: array-based FIFO queue; explores all connected vertices.\n\n"+
          "Use Add vertex to place a new marker on the map.\n"+
          "Use Add edge to connect it to the existing walking network.\n\n"+
          "All map locations and weights are fictional; no live GPS or actual campus data.";
        JOptionPane.showMessageDialog(frame,new JScrollPane(textArea(summary)),"Graph data structure details",JOptionPane.INFORMATION_MESSAGE);
    }
    private void beginAddVertex() {
        if(graph.size()>=CampusGraph.CAPACITY) { JOptionPane.showMessageDialog(frame,"Graph capacity reached.");return; }
        addLocationMode=true;map.setPlacementMode(true);
        interactionHelp.setText("ADD VERTEX MODE: CLICK THE MAP WHERE YOUR NEW LOCATION SHOULD APPEAR");
        routeHeading.setText("Place a new graph vertex");
        routeDetail.setText("Click an open area of the map. You can then name your location.");
    }
    private void completePlacement(int x,int y) {
        if(!addLocationMode)return;
        JTextField name=new JTextField(20);
        JComboBox<String> category=new JComboBox<>(new String[]{"Academic","Student Facilities","Food & Drinks","Recreation","Residential","Health","Other"});
        JPanel fields=new JPanel(new GridLayout(4,1,5,5));
        fields.add(label("New location name:",12,TEXT,true));fields.add(name);
        fields.add(label("Category:",12,TEXT,true));fields.add(category);
        int ok=JOptionPane.showConfirmDialog(frame,fields,"Add location at ("+x+", "+y+")",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE);
        if(ok==JOptionPane.OK_OPTION) {
            String placeName=name.getText().trim();
            if(placeName.isEmpty()) {JOptionPane.showMessageDialog(frame,"Please enter a location name.");return;}
            try {
                String code=nextCustomCode();
                graph.addVertex(new CampusLocation(code,placeName,(String)category.getSelectedItem(),x,y,true,true));
                refreshDestinations();
                map.repaint();
                routeHeading.setText("Added vertex: " + code + " — " + placeName);
                routeDetail.setText("This new location has no edges yet. Use '+ Add edge' to connect it.");
            } catch(IllegalArgumentException ex) {JOptionPane.showMessageDialog(frame,ex.getMessage(),"Invalid location",JOptionPane.WARNING_MESSAGE);}
        }
        addLocationMode=false;map.setPlacementMode(false);
        interactionHelp.setText("SCROLL TO ZOOM   /   DRAG TO PAN   /   CLICK TWO PINS   /   SELECT A ROUTE FROM THE MAP KEY");
    }
    private String nextCustomCode() {
        int n=1;
        while(findCode(String.format("X%02d",n))>=0) n++;
        return String.format("X%02d",n);
    }
    private void addEdgeDialog() {
        JComboBox<CampusLocation> a=new JComboBox<>(),b=new JComboBox<>();
        for(int i=0;i<graph.size();i++){a.addItem(graph.vertex(i));b.addItem(graph.vertex(i));}
        if(graph.size()>1)b.setSelectedIndex(1);
        JSpinner minutes=new JSpinner(new SpinnerNumberModel(3,1,999,1));
        JPanel p=new JPanel(new GridLayout(6,1,5,5));
        p.add(label("Location / vertex A:",12,TEXT,true));p.add(a);
        p.add(label("Location / vertex B:",12,TEXT,true));p.add(b);
        p.add(label("Walking time (minutes):",12,TEXT,true));p.add(minutes);
        int ok=JOptionPane.showConfirmDialog(frame,p,"Create or update a weighted edge",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE);
        if(ok!=JOptionPane.OK_OPTION)return;
        try {
            int x=graphIndexOf((CampusLocation)a.getSelectedItem());
            int y=graphIndexOf((CampusLocation)b.getSelectedItem());
            int weight=(Integer)minutes.getValue();
            graph.addEdge(x,y,weight);
            graphStats.setText(graph.size()+" vertices  |  "+graph.countEdges()+" edges  |  weighted graph");
            edgesCheck.setSelected(true);map.setGraphVisible(true);map.repaint();
            if(from>=0&&to>=0)setRoute(from,to);
            JOptionPane.showMessageDialog(frame,"Edge saved: " + graph.vertex(x).code + " <-> " + graph.vertex(y).code +
                            " ("+weight+" min).\nThe adjacency matrix and route planner now use this edge.",
                    "Connection added",JOptionPane.INFORMATION_MESSAGE);
        }catch(IllegalArgumentException ex){JOptionPane.showMessageDialog(frame,ex.getMessage(),"Invalid connection",JOptionPane.WARNING_MESSAGE);}
    }
    private void resetData() {
        int ok=JOptionPane.showConfirmDialog(frame,"Reset all custom locations and edges to the sample campus?",
                "Reset graph",JOptionPane.YES_NO_OPTION);
        if(ok!=JOptionPane.YES_OPTION)return;
        frame.dispose();new SmartCampusNavigator(CampusGraph.sampleCampus()).launch();
    }
    private void showZoom(double z) { if(zoomText!=null) zoomText.setText(Math.round(z*100)+"%"); }

    private static JPanel card() {
        JPanel p=new JPanel();p.setBackground(Color.WHITE);
        p.setBorder(new CompoundBorder(new LineBorder(BORDER,1,true),new EmptyBorder(16,16,15,16)));
        return p;
    }
    private static JLabel label(String text,int size,Color color,boolean bold) {
        JLabel l=new JLabel(text);l.setFont(new Font("SansSerif",bold?Font.BOLD:Font.PLAIN,size));l.setForeground(color);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);return l;
    }
    private static void heading(JPanel p,String heading,String caption) {
        p.add(label(heading,15,NAVY,true));p.add(Box.createVerticalStrut(4));
        p.add(label(caption,11,MUTED,false));
    }
    private static JButton button(String name, boolean primary) {
        JButton b=new JButton(name);
        b.setFont(new Font("SansSerif",Font.BOLD,11));b.setFocusable(false);
        b.setForeground(primary?Color.WHITE:NAVY);
        b.setBackground(primary?BLUE:Color.WHITE);b.setOpaque(true);
        b.setBorder(new CompoundBorder(new LineBorder(primary?BLUE:BORDER,1,true),new EmptyBorder(10,10,10,10)));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }
    private static JCheckBox checkbox(String text) {
        JCheckBox b=new JCheckBox(text);b.setOpaque(false);b.setFont(new Font("SansSerif",Font.PLAIN,11));b.setForeground(TEXT);
        b.setFocusable(false);return b;
    }
    private static JTextArea textArea(String contents) {
        JTextArea t=new JTextArea(contents,16,54);
        t.setEditable(false);t.setFont(new Font("Monospaced",Font.PLAIN,13));
        t.setBackground(Color.WHITE);t.setForeground(TEXT);t.setMargin(new Insets(12,12,12,12));
        return t;
    }
}
