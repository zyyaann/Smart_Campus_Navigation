import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;

/** Zoomable vector-drawn fictional campus; graph path sits on top of the map. */
public final class CampusMapPanel extends JPanel {
    public static final int WORLD_WIDTH = 1500;
    public static final int WORLD_HEIGHT = 1070;

    public interface PickListener { void onVertexPicked(int vertex); }
    public interface PlaceListener { void onPositionChosen(int x, int y); }
    public interface ZoomListener { void onZoomChanged(double scale); }

    private static final Color INK = new Color(27, 50, 75);
    private static final Color SLATE = new Color(93, 114, 133);
    private static final Color PATH = new Color(235, 205, 164);
    private static final Color ROAD = new Color(196, 207, 210);
    private static final Color ROUTE = new Color(15, 115, 226);
    private static final Color TEAL = new Color(14, 151, 140);
    private static final Color BLUE = new Color(114, 173, 224);
    private static final Color CYAN = new Color(111, 210, 209);
    private static final Color AMBER = new Color(239, 181, 81);
    private static final Color PURPLE = new Color(145, 154, 207);
    private static final Color GRASS = new Color(232, 243, 226);

    // The same colours are used by the sidebar route cards and map lines.
    private static final Color[] ROUTE_COLOURS = {
        new Color(37, 99, 235),    // R1 - blue
        new Color(217, 119, 6),    // R2 - amber
        new Color(124, 58, 237),   // R3 - violet
        new Color(13, 148, 136),   // R4 - teal
        new Color(219, 39, 119),   // R5 - pink
        new Color(101, 116, 24),   // R6 - olive
        new Color(8, 145, 178),    // R7 - cyan
        new Color(220, 38, 38)     // R8 - red
    };

    /** Colour assigned to a ranked route, shared with the route list. */
    public static Color routeColor(int routeIndex) {
        return ROUTE_COLOURS[Math.floorMod(routeIndex, ROUTE_COLOURS.length)];
    }

    public interface RoutePickListener { void onRoutePicked(int routeIndex); }

    private final CampusGraph graph;
    private final PickListener onPick;
    private final PlaceListener onPlace;
    private final ZoomListener onZoom;
    private double zoom = 1;
    private double offsetX, offsetY;
    private Point dragging;
    private Point pressPoint;
    private boolean dragged;
    private boolean showingGraph = false;
    private boolean showingWeights = false;
    private boolean showingJunctions = false;
    private boolean placementMode = false;
    private int hover = -1;
    private int start = -1, finish = -1;
    private int[] highlighted = new int[0];
    private int[] bfsOrder = new int[0];
    private RouteResult[] alternativeRoutes = new RouteResult[0];
    private int selectedRoute = -1;
    private int hoveredRoute = -1;
    private int hoveredLegendRoute = -1;
    private RoutePickListener onRoutePick;

    public CampusMapPanel(CampusGraph graph, PickListener onPick,
                          PlaceListener onPlace, ZoomListener onZoom) {
        this.graph = graph;
        this.onPick = onPick;
        this.onPlace = onPlace;
        this.onZoom = onZoom;
        setBackground(new Color(238, 244, 246));
        setDoubleBuffered(true);
        addMouseWheelListener(e -> zoomAbout(Math.pow(1.15, -e.getPreciseWheelRotation()), e.getX(), e.getY()));
        MouseAdapter mouse = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                dragging = e.getPoint();
                pressPoint = e.getPoint();
                dragged = false;
            }
            @Override public void mouseDragged(MouseEvent e) {
                if (dragging == null) return;
                if (pressPoint.distance(e.getPoint()) > 5) dragged = true;
                offsetX += e.getX() - dragging.x;
                offsetY += e.getY() - dragging.y;
                dragging = e.getPoint();
                repaint();
            }
            @Override public void mouseReleased(MouseEvent e) {
                if (!dragged && SwingUtilities.isLeftMouseButton(e)) {
                    // The route chooser is screen-fixed (unaffected by zoom and pan).
                    int legendPick = routeLegendAt(e.getPoint());
                    if (!placementMode && legendPick >= 0) {
                        if (onRoutePick != null) onRoutePick.onRoutePicked(legendPick);
                        dragging = null;
                        return;
                    }
                    Point2D p = screenToWorld(e.getPoint());
                    if (placementMode) {
                        if (p.getX() >= 15 && p.getX() < WORLD_WIDTH-15 && p.getY() >= 15 && p.getY() < WORLD_HEIGHT-15)
                            onPlace.onPositionChosen((int)p.getX(), (int)p.getY());
                    } else {
                        int hit = findVertex(p, true);
                        if (hit >= 0) onPick.onVertexPicked(hit);
                        else {
                            int routeIndex = routeAt(p);
                            if (routeIndex >= 0 && onRoutePick != null)
                                onRoutePick.onRoutePicked(routeIndex);
                        }
                    }
                }
                dragging = null;
            }
            @Override public void mouseMoved(MouseEvent e) {
                Point2D worldPoint = screenToWorld(e.getPoint());
                int legendHit = placementMode ? -1 : routeLegendAt(e.getPoint());
                int hit = legendHit < 0 ? findVertex(worldPoint, true) : -1;
                int routeHit = (!placementMode && hit < 0 && legendHit < 0) ? routeAt(worldPoint) : -1;
                if (hover != hit || hoveredRoute != routeHit || hoveredLegendRoute != legendHit) {
                    hover = hit;
                    hoveredRoute = routeHit;
                    hoveredLegendRoute = legendHit;
                    repaint();
                }
                setCursor(Cursor.getPredefinedCursor(placementMode ? Cursor.CROSSHAIR_CURSOR :
                        hit >= 0 || routeHit >= 0 || legendHit >= 0 ? Cursor.HAND_CURSOR : Cursor.MOVE_CURSOR));
                if (legendHit >= 0)
                    setToolTipText("Show route " + (legendHit + 1) + " on the map: " +
                            alternativeRoutes[legendHit].totalMinutes + " min");
                else if (hit >= 0 && !placementMode)
                    setToolTipText(graph.vertex(hit).name + "  |  Click to select location");
                else if (routeHit >= 0)
                    setToolTipText("Selected route " + (routeHit + 1) + " | " +
                            alternativeRoutes[routeHit].totalMinutes + " min");
                else setToolTipText(placementMode ? "Click anywhere to add a location" : null);
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addComponentListener(new ComponentAdapter() {
            boolean first = true;
            @Override public void componentResized(ComponentEvent e) {
                if (first && getWidth() > 0 && getHeight() > 0) { first=false; fit(); }
            }
        });
    }

    /** Keep all ranked routes selectable, but draw only one at a time to prevent overlap. */
    public void setRouteOptions(RouteResult[] routes, int activeIndex) {
        alternativeRoutes = routes == null ? new RouteResult[0] : routes.clone();
        selectedRoute = activeIndex;
        hoveredRoute = -1;
        hoveredLegendRoute = -1;
        repaint();
    }
    public void clearRouteOptions() { setRouteOptions(null, -1); }
    public void setRoutePickListener(RoutePickListener listener) { onRoutePick = listener; }

    public void setSelections(int s, int f, int[] route) {
        start = s; finish = f; highlighted = route == null ? new int[0] : route;
        bfsOrder = new int[0]; repaint();
    }
    public void highlightBFS(int[] order) { bfsOrder = order == null ? new int[0] : order; highlighted = new int[0]; repaint(); }
    public void setGraphVisible(boolean b) { showingGraph=b; repaint(); }
    public void setWeightsVisible(boolean b) { showingWeights=b; repaint(); }
    public void setJunctionsVisible(boolean b) { showingJunctions=b; repaint(); }
    public void setPlacementMode(boolean b) {
        placementMode=b;
        setCursor(Cursor.getPredefinedCursor(b ? Cursor.CROSSHAIR_CURSOR : Cursor.MOVE_CURSOR));
        repaint();
    }
    public void focusOn(int id) {
        CampusLocation location=graph.vertex(id);
        offsetX=getWidth()/2.0 - location.x*zoom;
        offsetY=getHeight()/2.0 - location.y*zoom;
        repaint();
    }
    public void fit() {
        if(getWidth() < 5 || getHeight() < 5) return;
        zoom = Math.min((getWidth()-30.0)/WORLD_WIDTH, (getHeight()-30.0)/WORLD_HEIGHT);
        zoom = Math.max(.22, zoom);
        offsetX = (getWidth()-WORLD_WIDTH*zoom)/2;
        offsetY = (getHeight()-WORLD_HEIGHT*zoom)/2;
        onZoom.onZoomChanged(zoom);
        repaint();
    }
    public void zoomAtCenter(double factor) { zoomAbout(factor, getWidth()/2.0, getHeight()/2.0); }
    private void zoomAbout(double factor, double px, double py) {
        double worldX=(px-offsetX)/zoom, worldY=(py-offsetY)/zoom;
        zoom=Math.max(.3, Math.min(4.5, zoom*factor));
        offsetX=px-worldX*zoom; offsetY=py-worldY*zoom;
        onZoom.onZoomChanged(zoom);
        repaint();
    }
    /** Test helper: translate a graph vertex into a click position on the map panel. */
    Point screenPointOf(int index) {
        CampusLocation p = graph.vertex(index);
        return new Point((int)Math.round(offsetX + p.x*zoom),
                         (int)Math.round(offsetY + p.y*zoom));
    }
    private Point2D screenToWorld(Point p) { return new Point2D.Double((p.x-offsetX)/zoom,(p.y-offsetY)/zoom); }
    private int findVertex(Point2D p, boolean destinationsOnly) {
        // Hit radius adapts to zoom so pins remain usable at normal overview scale.
        double radius = Math.max(17, 14 / zoom);
        int closest = -1;
        double best = radius*radius;
        for (int i=0;i<graph.size();i++) {
            CampusLocation v=graph.vertex(i);
            if (destinationsOnly && !v.destination) continue;
            double dx=p.getX()-v.x, dy=p.getY()-v.y;
            double ds=dx*dx+dy*dy;
            if(ds < best) { best=ds; closest=i; }
        }
        return closest;
    }

    @Override protected void paintComponent(Graphics gg) {
        super.paintComponent(gg);
        Graphics2D g=(Graphics2D)gg.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.translate(offsetX, offsetY);
        g.scale(zoom, zoom);
        drawCampus(g);
        drawPathOverlay(g);
        drawPins(g);
        g.dispose();
        drawRouteLegend((Graphics2D) gg);
    }

    private void drawCampus(Graphics2D g) {
        g.setColor(new Color(213, 227, 224)); g.fillRoundRect(7,9,WORLD_WIDTH-11,WORLD_HEIGHT-15,34,34);
        g.setColor(GRASS); g.fillRoundRect(0,0,WORLD_WIDTH-18,WORLD_HEIGHT-19,31,31);
        // District backgrounds are decorative only; the junctions and edges drive navigation.
        g.setColor(new Color(221,239,216)); g.fillRoundRect(62,350,570,445,36,36);
        g.setColor(new Color(227,241,239)); g.fillRoundRect(824,347,430,546,38,38);
        g.setColor(new Color(249,236,216)); g.fillRoundRect(52,761,285,260,38,38);
        g.setColor(new Color(251,240,211)); g.fillRoundRect(1227,680,229,319,38,38);
        g.setColor(new Color(218,237,229)); g.fillRoundRect(367,120,373,213,65,65);
        g.setColor(new Color(230,238,250)); g.fillRoundRect(940,110,286,206,42,42);
        drawLakes(g);
        drawRoads(g);
        drawWalkingNetwork(g);
        drawLandscape(g);
        drawParking(g);
        drawResidential(g);
        drawCampusBuildings(g);
        drawMapFurniture(g);
    }

    private static void stroke(Graphics2D g, Color c, float width, double... pts) {
        Path2D path=new Path2D.Double(); path.moveTo(pts[0],pts[1]);
        for(int i=2;i<pts.length;i+=2) path.lineTo(pts[i],pts[i+1]);
        g.setColor(c); g.setStroke(new BasicStroke(width,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.draw(path);
    }
    private static void road(Graphics2D g, double... path) {
        stroke(g, Color.WHITE, 52, path);
        stroke(g, ROAD, 43, path);
        stroke(g, new Color(222,231,232), 33, path);
    }
    private void drawRoads(Graphics2D g) {
        // Inspired by the reference's north entrance and two residential wings.
        road(g, 766,-25,766,340,775,460,765,620,770,885,719,1003);
        road(g, 766,337,610,352,377,355,330,401,320,530,320,751,257,845,340,991,680,1011,967,1005,1190,936,1350,927);
        road(g, 766,356,1026,360,1205,422,1271,545,1274,696,1353,787,1353,922);
        road(g, 770,628,608,633,373,652,320,751);
        road(g, 772,624,996,629,1205,630,1274,695);
        road(g, 770,829,598,835,351,835);
        road(g, 773,830,1001,836,1214,838);
        road(g, 355,430,355,637,355,829);
        road(g, 1201,474,1201,627,1201,842);
        for(int[] xy: new int[][]{{766,356},{766,626},{770,831},{1201,629},{355,835}}) {
            g.setColor(Color.WHITE);g.fillOval(xy[0]-37,xy[1]-37,74,74);
            g.setColor(ROAD);g.fillOval(xy[0]-30,xy[1]-30,60,60);
            g.setColor(new Color(171,212,165));g.fillOval(xy[0]-19,xy[1]-19,38,38);
            g.setColor(new Color(222,236,205));g.fillOval(xy[0]-9,xy[1]-9,18,18);
        }
        stroke(g,new Color(255,255,255,205),2,766,2,766,157);
        stroke(g,new Color(255,255,255,205),2,766,218,766,322);
    }
    private void drawLakes(Graphics2D g) {
        Path2D lake=new Path2D.Double();
        lake.moveTo(410,228); lake.curveTo(408,171,488,175,503,188);
        lake.curveTo(530,154,623,178,620,221); lake.curveTo(671,256,602,315,552,300);
        lake.curveTo(515,335,409,296,410,228); lake.closePath();
        g.setColor(new Color(188,222,211));g.setStroke(new BasicStroke(14));g.draw(lake);
        g.setColor(new Color(157,211,229));g.fill(lake);
        g.setColor(new Color(115,188,205));g.setStroke(new BasicStroke(3));g.draw(lake);
        for(int y=203;y<302;y+=21) for(int x=424;x<620;x+=33) {
            if(lake.contains(x,y)) { g.setColor(new Color(250,255,255,110));g.fillOval(x,y,12,3); }
        }
        g.setColor(new Color(79,153,172));g.setFont(new Font("SansSerif",Font.BOLD,22));
        centered(g,"LAKESIDE",521,258);
        // Additional ornamental ponds near the north entry.
        g.setColor(new Color(142,201,214));g.fillOval(835,172,84,43);
        g.setColor(new Color(110,180,198));g.drawOval(835,172,84,43);
        g.setColor(new Color(142,201,214));g.fillOval(862,256,49,28);
    }
    private void drawWalkingNetwork(Graphics2D g) {
        // Every edge is also a visible pedestrian path on the illustrated map.
        for(int a=0;a<graph.size();a++) for(int b=a+1;b<graph.size();b++) {
            if(graph.weight(a,b)==0) continue;
            CampusLocation x=graph.vertex(a), y=graph.vertex(b);
            stroke(g,new Color(255,250,238,225),16,x.x,x.y,y.x,y.y);
            stroke(g,PATH,9,x.x,x.y,y.x,y.y);
        }
    }
    private void drawLandscape(Graphics2D g) {
        // Formal central gardens and amphitheatre circle.
        g.setColor(new Color(208,232,206));g.fillOval(682,540,174,165);
        g.setColor(new Color(178,213,176));g.setStroke(new BasicStroke(4));g.drawOval(682,540,174,165);
        g.setColor(new Color(255,247,226));g.fillOval(717,577,104,92);
        g.setColor(new Color(181,198,184));g.drawOval(717,577,104,92);
        g.setColor(new Color(201,226,196));g.fillRoundRect(865,878,157,121,25,25);
        for(int i=0;i<10;i++) {
            double a=2*Math.PI*i/10;
            tree(g, (int)(943+61*Math.cos(a)),(int)(939+42*Math.sin(a)),17);
        }
        int[][] trees = {
          {114,315},{155,318},{203,318},{260,318},{312,318},{407,349},{438,346},{478,346},{520,347},{566,348},
          {606,395},{653,405},{697,413},{836,337},{875,341},{917,344},{997,330},{1059,329},{1122,351},{1182,370},
          {81,395},{81,451},{78,514},{82,576},{79,640},{91,704},{115,737},{418,380},{428,489},{414,518},
          {611,612},{595,659},{592,718},{601,783},{854,514},{990,498},{1015,541},{1023,693},{1031,863},
          {1198,708},{1234,713},{1250,766},{1420,724},{1433,965},{1255,970},{1122,969},{1081,984},
          {558,986},{602,986},{643,993},{696,989},{758,984},{790,991},{820,989},{378,973},{353,942},
          {76,772},{81,930},{99,984},{302,990},{1459,580},{1458,615}
        };
        for(int[] p:trees) tree(g,p[0],p[1],19);
        for(int i=0;i<23;i++) { tree(g, 378 + i*36, 107, 15); }
        for(int i=0;i<7;i++) { tree(g, 131 + i*29, 342, 12); }
        // Small garden beds.
        garden(g,649,468,65,23);garden(g,1008,480,57,19);garden(g,407,818,88,19);
        garden(g,1060,881,92,21);
    }
    private static void tree(Graphics2D g,int x,int y,int size) {
        g.setColor(new Color(96,143,89,38));g.fillOval(x-size/2+4,y-size/2+5,size+4,size+4);
        g.setColor(new Color(70,150,99));g.fillOval(x-size/2,y-size/2,size,size);
        g.setColor(new Color(157,205,122));g.fillOval(x-size/2+3,y-size/2+3,size/2,size/2);
    }
    private static void garden(Graphics2D g,int x,int y,int w,int h) {
        g.setColor(new Color(163,209,151));g.fillRoundRect(x,y,w,h,16,16);
        g.setColor(new Color(107,175,103));g.setStroke(new BasicStroke(2));g.drawRoundRect(x,y,w,h,16,16);
    }
    private static void parking(Graphics2D g,int x,int y,int count,boolean vertical) {
        int w = vertical ? 36 : count*19+10;
        int h = vertical ? count*19+10 : 37;
        g.setColor(new Color(247,248,247));g.fillRoundRect(x,y,w,h,7,7);
        g.setColor(new Color(173,188,190));g.setStroke(new BasicStroke(1.3f));
        for(int i=0;i<count;i++) {
            if(vertical) g.drawRect(x+5,y+7+i*19,26,15);
            else g.drawRect(x+7+i*19,y+5,15,27);
        }
    }
    private void drawParking(Graphics2D g) {
        parking(g,112,688,9,false); parking(g,385,376,9,false);
        parking(g,835,372,11,false);parking(g,1238,377,8,false);
        parking(g,1040,910,7,false);parking(g,369,968,8,false);
        parking(g,1374,510,7,true);
        parking(g,1068,295,6,false);
    }
    private void drawResidential(Graphics2D g) {
        int[][] alpha={{99,803},{180,795},{105,900},{190,920},{271,923},{255,773}};
        for(int i=0;i<alpha.length;i++) {
            int[] p=alpha[i];
            building(g,p[0],p[1],57,37,AMBER,"A"+(i+1),false);
        }
        int[][] beta={{1272,717},{1350,734},{1280,792},{1370,816},{1270,898},{1358,914}};
        for(int i=0;i<beta.length;i++) {
            int[] p=beta[i];
            building(g,p[0],p[1],63,38,AMBER,"B"+(i+1),false);
        }
        label(g,"ALPHA RESIDENCES",170,982,14,INK);
        label(g,"BETA RESIDENCES",1339,991,14,INK);
    }
    private void drawCampusBuildings(Graphics2D g) {
        building(g,120,383,172,162,new Color(99,185,125),"",false);
        drawSportsField(g);
        building(g,445,396,140,84,CYAN,"CAFETERIA",true);
        building(g,420,545,148,85,BLUE,"SCIENCE A",true);
        building(g,415,684,154,86,BLUE,"SCIENCE B",true);
        building(g,835,401,194,83,BLUE,"CAMPUS LIBRARY",true);
        building(g,828,552,177,86,PURPLE,"ADMIN OFFICE",true);
        building(g,713,690,160,88,CYAN,"STUDENT CENTRE",true);
        building(g,1022,571,169,90,BLUE,"BUSINESS FACULTY",true);
        building(g,1029,741,169,89,BLUE,"COMPUTING",true);
        building(g,652,885,111,84,CYAN,"CLINIC",true);
        building(g,394,881,158,95,PURPLE,"GRAND HALL",true);
        building(g,990,205,170,85,BLUE,"INNOVATION",true);
        building(g,1231,433,89,80,new Color(221,182,116),"SURAU",true);
        // A rich set of secondary campus structures, visual-only not selectable vertices.
        building(g,401,781,93,45,new Color(173,196,209),"WORKSHOPS",false);
        building(g,1124,398,100,48,new Color(180,197,202),"SERVICE",false);
        building(g,840,284,101,42,new Color(187,198,211),"LAB ANNEX",false);
        building(g,1021,864,94,44,new Color(177,202,214),"STUDIOS",false);
        building(g,526,882,71,58,new Color(173,202,217),"ARTS",false);
        building(g,626,729,73,48,new Color(190,207,220),"LECTURE",false);
        // North academic cluster, like the upper development area in the plan.
        building(g,990,120,93,56,new Color(158,192,222),"LAB 1",false);
        building(g,1090,120,91,56,new Color(158,192,222),"LAB 2",false);
        drawBotanicalGarden(g);
    }
    private static void building(Graphics2D g,int x,int y,int w,int h,Color fill,String title,boolean prominent) {
        g.setColor(new Color(58,76,85,40));g.fillRoundRect(x+5,y+7,w,h,12,12);
        g.setColor(Color.WHITE);g.fillRoundRect(x-4,y-4,w+8,h+8,13,13);
        g.setColor(fill);g.fillRoundRect(x,y,w,h,8,8);
        g.setColor(new Color(255,255,255,95));g.fillRoundRect(x+8,y+7,w-16,Math.min(18,h/4),4,4);
        g.setColor(new Color(73,104,120,60));g.setStroke(new BasicStroke(2));g.drawRoundRect(x,y,w,h,8,8);
        // Roof stripes and windows.
        for(int a=x+16;a<x+w-19;a+=34) {
            g.setColor(new Color(249,252,254,116));g.fillRoundRect(a,y+28,21,8,3,3);
        }
        if(!title.isEmpty()) {
            g.setFont(new Font("SansSerif",Font.BOLD,prominent?15:11));
            g.setColor(new Color(27,55,77));
            centered(g,title,x+w/2,y+h/2+11);
        }
    }
    private static void drawSportsField(Graphics2D g) {
        g.setColor(new Color(49,144,90));g.fillRoundRect(143,397,127,132,8,8);
        g.setColor(new Color(248,255,245));g.setStroke(new BasicStroke(2.6f));
        g.drawRect(155,410,103,106);g.drawLine(206,410,206,516);
        g.drawOval(191,448,30,30);g.drawRect(155,435,19,57);g.drawRect(239,435,19,57);
        g.setColor(INK);g.setFont(new Font("SansSerif",Font.BOLD,17));centered(g,"SPORTS FIELD",203,567);
    }
    private static void drawBotanicalGarden(Graphics2D g) {
        g.setColor(new Color(120,188,135));g.setStroke(new BasicStroke(3));
        g.drawRoundRect(862,883,135,110,24,24);
        stroke(g,new Color(241,240,204),10,888,957,919,922,954,949,973,911);
        g.setColor(INK);g.setFont(new Font("SansSerif",Font.BOLD,13));centered(g,"BOTANICAL",927,899);
    }
    private void drawMapFurniture(Graphics2D g) {
        // A title plaque is drawn inside map coordinates so it scales with zoom.
        g.setColor(new Color(255,255,255,235));g.fillRoundRect(48,27,334,75,17,17);
        g.setColor(new Color(37,67,92));g.setFont(new Font("SansSerif",Font.BOLD,25));
        g.drawString("UiTM KAMPUS TAPAH",67,63);
        g.setColor(SLATE);g.setFont(new Font("SansSerif",Font.PLAIN,14));
        g.drawString("Illustrative university map  /  CSC508",67,85);
        g.setColor(INK);g.setFont(new Font("SansSerif",Font.BOLD,20));centered(g,"N",1409,68);
        Path2D arrow=new Path2D.Double();
        arrow.moveTo(1409,74);arrow.lineTo(1391,116);arrow.lineTo(1409,104);arrow.lineTo(1427,116);arrow.closePath();
        g.fill(arrow);
        g.setColor(new Color(255,255,255,225));g.fillRoundRect(48,1033,460,27,13,13);
        g.setColor(SLATE);g.setFont(new Font("SansSerif",Font.BOLD,12));
        g.drawString("SIMULATED CAMPUS  •  ILLUSTRATIVE WALKING TIMES",65,1051);
        g.setColor(new Color(255,255,255,230));g.fillRoundRect(1005,26,280,38,14,14);
        g.setColor(TEAL);g.fillOval(1023,39,11,11);g.setColor(INK);
        g.drawString("CLICK TWO CAMPUS PINS TO ROUTE",1044,51);
    }
    private static void label(Graphics2D g,String t,int x,int y,int sz,Color color) {
        g.setColor(color);g.setFont(new Font("SansSerif",Font.BOLD,sz));centered(g,t,x,y);
    }
    private static void centered(Graphics2D g,String s,int cx,int baseline) {
        FontMetrics fm=g.getFontMetrics();g.drawString(s,cx-fm.stringWidth(s)/2,baseline);
    }

    /**
     * Only the chosen route is rendered.  Different paths may share real
     * walkways, so overlaying eight full lines is visually ambiguous.
     * Users still choose any alternative using the on-map route selector.
     */
    private void drawPathOverlay(Graphics2D g) {
        if(showingGraph) {
            for(int a=0;a<graph.size();a++) for(int b=a+1;b<graph.size();b++) {
                int w=graph.weight(a,b); if(w==0) continue;
                CampusLocation p=graph.vertex(a),q=graph.vertex(b);
                stroke(g,new Color(40,112,159,145),3,p.x,p.y,q.x,q.y);
                if(showingWeights) drawWeight(g,(p.x+q.x)/2,(p.y+q.y)/2,w);
            }
        }
        if(bfsOrder.length>0) {
            for(int i=0;i<bfsOrder.length;i++) {
                CampusLocation p=graph.vertex(bfsOrder[i]);
                g.setColor(new Color(218,130,63,105));
                g.fillOval(p.x-19,p.y-19,38,38);
            }
            return;
        }
        if(alternativeRoutes.length>0 && selectedRoute>=0 && selectedRoute<alternativeRoutes.length) {
            drawSelectedRoute(g,alternativeRoutes[selectedRoute],routeColor(selectedRoute));
            drawRouteBadge(g, selectedRoute);
        } else if(highlighted.length>1) {
            drawSelectedRoute(g, new RouteResult(true, highlighted, 0, 0), ROUTE);
        }
    }

    /** Join each consecutive edge into one continuous polyline (no displaced lanes). */
    private void drawSelectedRoute(Graphics2D g, RouteResult route, Color color) {
        if(route.path.length<2) return;
        Path2D.Double line = new Path2D.Double();
        for(int i=0;i<route.path.length;i++) {
            CampusLocation p=graph.vertex(route.path[i]);
            if(i==0) line.moveTo(p.x,p.y); else line.lineTo(p.x,p.y);
        }
        g.setStroke(new BasicStroke(17f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.setColor(new Color(255,255,255,238)); g.draw(line);
        g.setStroke(new BasicStroke(11f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.setColor(new Color(24,46,64,180)); g.draw(line);
        g.setStroke(new BasicStroke(7f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.setColor(color);g.draw(line);

        // A small direction arrow on the longest segment; avoid arrow clutter.
        int longest=1; double best=0;
        for(int j=1;j<route.path.length;j++) {
            CampusLocation a=graph.vertex(route.path[j-1]),b=graph.vertex(route.path[j]);
            double length=Math.hypot(a.x-b.x,a.y-b.y);
            if(length>best){best=length;longest=j;}
        }
        if(best>48) {
            CampusLocation a=graph.vertex(route.path[longest-1]),b=graph.vertex(route.path[longest]);
            drawRouteArrow(g,new double[]{a.x,a.y,b.x,b.y},Color.WHITE);
        }
    }

    /** Keep the route label attached to the selected route only. */
    private void drawRouteBadge(Graphics2D g, int routeIndex) {
        RouteResult route=alternativeRoutes[routeIndex];
        if(route.path.length<2)return;
        int bestSegment=1;
        double bestLength=0;
        for(int j=1;j<route.path.length;j++) {
            CampusLocation a=graph.vertex(route.path[j-1]),b=graph.vertex(route.path[j]);
            double length=Math.hypot(a.x-b.x,a.y-b.y);
            if(length>bestLength){bestLength=length;bestSegment=j;}
        }
        CampusLocation a=graph.vertex(route.path[bestSegment-1]);
        CampusLocation b=graph.vertex(route.path[bestSegment]);
        double dx=b.x-a.x,dy=b.y-a.y,len=Math.max(1,Math.hypot(dx,dy));
        int x=(int)Math.round((a.x+b.x)*0.5-dy/len*21);
        int y=(int)Math.round((a.y+b.y)*0.5+dx/len*21);
        String title="R"+(routeIndex+1)+"  |  "+route.totalMinutes+" min";
        g.setFont(new Font("SansSerif",Font.BOLD,13));
        int w=g.getFontMetrics().stringWidth(title)+23,h=27;
        g.setColor(new Color(255,255,255,248));
        g.fillRoundRect(x-w/2-3,y-h/2-3,w+6,h+6,16,16);
        g.setColor(routeColor(routeIndex));
        g.fillRoundRect(x-w/2,y-h/2,w,h,14,14);
        g.setColor(Color.WHITE);centered(g,title,x,y+5);
    }

    private void drawRouteArrow(Graphics2D g, double[] s, Color color) {
        double dx=s[2]-s[0],dy=s[3]-s[1],len=Math.hypot(dx,dy);
        if(len<38)return;
        double x=(s[0]+s[2])*0.5,y=(s[1]+s[3])*0.5;
        double ux=dx/len,uy=dy/len;
        Path2D a=new Path2D.Double();
        a.moveTo(x+ux*9,y+uy*9);
        a.lineTo(x-ux*5-uy*5,y-uy*5+ux*5);
        a.lineTo(x-ux*5+uy*5,y-uy*5-ux*5);
        a.closePath();g.setColor(color);g.fill(a);
    }

    /** Hovering the selected route returns just that route. */
    private int routeAt(Point2D p) {
        if(placementMode || selectedRoute<0 || selectedRoute>=alternativeRoutes.length)return -1;
        int[] path=alternativeRoutes[selectedRoute].path;
        double allowed=Math.pow(Math.max(9,7/zoom),2);
        for(int i=1;i<path.length;i++) {
            CampusLocation a=graph.vertex(path[i-1]),b=graph.vertex(path[i]);
            if(Line2D.ptSegDistSq(a.x,a.y,b.x,b.y,p.getX(),p.getY())<allowed)
                return selectedRoute;
        }
        return -1;
    }

    private static final int LEGEND_WIDTH = 272;
    private static final int LEGEND_TOP = 16;
    private static final int LEGEND_ROW_TOP = 63;
    private static final int LEGEND_ROW_HEIGHT = 30;

    /** Return clicked row of the route chooser in screen (not world) coordinates. */
    private int routeLegendAt(Point p) {
        if(placementMode || alternativeRoutes.length==0 || selectedRoute<0 || bfsOrder.length>0)return -1;
        int x=Math.max(12,getWidth()-LEGEND_WIDTH-18);
        int y=LEGEND_TOP+LEGEND_ROW_TOP;
        int row=(p.y-y)/LEGEND_ROW_HEIGHT;
        if(p.x<x+8 || p.x>x+LEGEND_WIDTH-8 || p.y<y || row<0 || row>=alternativeRoutes.length)
            return -1;
        return row;
    }

    /** Fixed overlay: route list is clickable, and only its selected path appears. */
    private void drawRouteLegend(Graphics2D raw) {
        if(alternativeRoutes.length==0 || selectedRoute<0 || bfsOrder.length>0)return;
        Graphics2D g=(Graphics2D)raw.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int count=alternativeRoutes.length;
        int x=Math.max(12,getWidth()-LEGEND_WIDTH-18),y=LEGEND_TOP;
        int h=LEGEND_ROW_TOP+count*LEGEND_ROW_HEIGHT+10;
        g.setColor(new Color(255,255,255,245));g.fillRoundRect(x,y,LEGEND_WIDTH,h,18,18);
        g.setColor(new Color(195,207,217));g.drawRoundRect(x,y,LEGEND_WIDTH,h,18,18);
        g.setFont(new Font("SansSerif",Font.BOLD,13));g.setColor(INK);
        g.drawString("CHOOSE A ROUTE",x+15,y+22);
        g.setFont(new Font("SansSerif",Font.PLAIN,11));g.setColor(SLATE);
        g.drawString("One route at a time - no overlap",x+15,y+40);
        for(int i=0;i<count;i++) {
            int rowY=y+LEGEND_ROW_TOP+i*LEGEND_ROW_HEIGHT;
            boolean selected=i==selectedRoute;
            if(selected || i==hoveredLegendRoute) {
                g.setColor(selected?new Color(223,238,255):new Color(241,245,250));
                g.fillRoundRect(x+8,rowY-2,LEGEND_WIDTH-16,LEGEND_ROW_HEIGHT-1,9,9);
            }
            g.setColor(routeColor(i));
            g.setStroke(new BasicStroke(selected?6:4,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            g.drawLine(x+19,rowY+12,x+48,rowY+12);
            g.setFont(new Font("SansSerif",selected?Font.BOLD:Font.PLAIN,12));
            g.setColor(INK);
            g.drawString("R"+(i+1)+"  " +alternativeRoutes[i].totalMinutes+" min",x+60,rowY+16);
            if(i==0){g.setFont(new Font("SansSerif",Font.BOLD,10));g.setColor(new Color(16,130,102));g.drawString("BEST",x+168,rowY+16);}
            if(selected){g.setFont(new Font("SansSerif",Font.BOLD,10));g.setColor(routeColor(i));g.drawString("ACTIVE",x+221,rowY+16);}
        }
        g.dispose();
    }

    private void drawWeight(Graphics2D g,int x,int y,int w) {
        String s=w+"m";
        g.setFont(new Font("SansSerif",Font.BOLD,11));
        int width=g.getFontMetrics().stringWidth(s)+11;
        g.setColor(new Color(255,255,255,239));g.fillRoundRect(x-width/2,y-11,width,19,9,9);
        g.setColor(new Color(68,102,127));centered(g,s,x,y+2);
    }
    private void arrow(Graphics2D g,int x1,int y1,int x2,int y2) {
        double angle=Math.atan2(y2-y1,x2-x1);
        double midX=(x1+x2)*0.5, midY=(y1+y2)*0.5;
        double size=11;
        Path2D a=new Path2D.Double();
        a.moveTo(midX+Math.cos(angle)*size,midY+Math.sin(angle)*size);
        a.lineTo(midX-Math.cos(angle-.6)*size,midY-Math.sin(angle-.6)*size);
        a.lineTo(midX-Math.cos(angle+.6)*size,midY-Math.sin(angle+.6)*size);
        a.closePath();g.setColor(Color.WHITE);g.fill(a);
    }
    private void drawPins(Graphics2D g) {
        for(int i=0;i<graph.size();i++) {
            CampusLocation p=graph.vertex(i);
            if(!p.destination && !showingJunctions && !showingGraph) continue;
            if(!p.destination) {
                g.setColor(new Color(49,98,121,210));g.fillOval(p.x-6,p.y-6,12,12);
                g.setColor(Color.WHITE);g.setStroke(new BasicStroke(1.5f));g.drawOval(p.x-6,p.y-6,12,12);
                continue;
            }
            boolean selectedStart=i==start, selectedFinish=i==finish, hovered=i==hover;
            int r=selectedStart||selectedFinish ? 22 : hovered?21:17;
            g.setColor(new Color(45,69,90,65));g.fillOval(p.x-r+4,p.y-r+7,r*2,r*2);
            g.setColor(Color.WHITE);g.fillOval(p.x-r-3,p.y-r-3,2*r+6,2*r+6);
            g.setColor(selectedStart?new Color(21,156,112):selectedFinish?new Color(224,84,96):hovered?ROUTE:new Color(40,72,105));
            g.fillOval(p.x-r,p.y-r,r*2,r*2);
            g.setColor(Color.WHITE);g.setFont(new Font("SansSerif",Font.BOLD,selectedStart||selectedFinish?17:13));
            String glyph=selectedStart?"S":selectedFinish?"D":p.code.substring(0,1);
            centered(g,glyph,p.x,p.y+5);
            // Label on a subtle white pill prevents text from disappearing over buildings.
            String txt=p.name;
            g.setFont(new Font("SansSerif",Font.BOLD,13));
            int w=g.getFontMetrics().stringWidth(txt)+20;
            int left=Math.max(6,Math.min(WORLD_WIDTH-w-24,p.x-w/2));
            int top=p.y+r+13;
            if(top+23>WORLD_HEIGHT-15) top=p.y-r-37;
            g.setColor(new Color(255,255,255,233));g.fillRoundRect(left,top,w,22,10,10);
            g.setColor(selectedStart?new Color(12,120,83):selectedFinish?new Color(179,49,69):INK);
            g.drawString(txt,left+10,top+15);
        }
        if(placementMode) {
            g.setColor(new Color(28,99,181,220));g.setFont(new Font("SansSerif",Font.BOLD,22));
            centered(g,"CLICK ON MAP TO PLACE A NEW VERTEX",750,1010);
        }
    }
}
