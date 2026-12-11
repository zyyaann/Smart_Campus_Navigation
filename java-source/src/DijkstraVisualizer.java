import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;

/** Presentation window: snapshots from CampusGraph.shortestPath, not a simulation. */
public final class DijkstraVisualizer extends JPanel {
    private static final Color NAVY=new Color(30,50,76), BLUE=new Color(22,100,213), TEAL=new Color(20,151,127),
            GOLD=new Color(204,119,20), MUTED=new Color(100,116,139), BACK=new Color(242,246,250);
    private final JComboBox<CampusLocation> start=new JComboBox<>(), finish=new JComboBox<>();
    private final JButton back=new JButton("Previous"), next=new JButton("Next step"), play=new JButton("Auto play"), reset=new JButton("Restart");
    private final JLabel counter=new JLabel(), result=new JLabel(), subtitle=new JLabel();
    private final JTextArea explanation=new JTextArea(4,40);
    private final DefaultTableModel model=new DefaultTableModel(new Object[]{"Vertex", "dist[] (min)", "previous[]", "visited[]"},0) {
        @Override public boolean isCellEditable(int r,int c){return false;}
    };
    private final JTable table=new JTable(model);
    private final GraphView view=new GraphView();
    private CampusGraph active;
    private DijkstraTrace trace;
    private int index, source, target;
    private final Timer timer=new Timer(1600,e -> { if(index+1<trace.size()) showStep(index+1); else stop(); });
    private boolean updating;

    public DijkstraVisualizer() {
        setLayout(new BorderLayout());
        JPanel root=new JPanel(new BorderLayout(12,12)); root.setBackground(BACK); root.setBorder(new EmptyBorder(16,16,16,16)); add(root, BorderLayout.CENTER);
        JPanel header=new JPanel(new BorderLayout(0,8)); header.setOpaque(false);
        JLabel title=label("DIJKSTRA'S SHORTEST PATH ALGORITHM",22,NAVY,true); header.add(title,BorderLayout.NORTH);
        JPanel controls=new JPanel(new FlowLayout(FlowLayout.LEFT,8,3)); controls.setOpaque(false);
        controls.add(new JLabel("Start:")); controls.add(start); controls.add(new JLabel("Destination:")); controls.add(finish);
        header.add(controls,BorderLayout.CENTER);
        subtitle.setForeground(MUTED); header.add(subtitle,BorderLayout.SOUTH); root.add(header,BorderLayout.NORTH);
        JPanel graphCard=new JPanel(new BorderLayout()); graphCard.setBackground(Color.WHITE); graphCard.setBorder(new EmptyBorder(10,10,10,10));
        graphCard.add(label("GRAPH VIEW  |  edge weights in minutes",13,NAVY,true),BorderLayout.NORTH); graphCard.add(view,BorderLayout.CENTER);
        JPanel legend=new JPanel(new FlowLayout(FlowLayout.CENTER,14,6)); legend.setOpaque(false);
        legend.add(label("● Not finalized",12,BLUE,true)); legend.add(label("● Finalized",12,TEAL,true)); legend.add(label("● Current vertex",12,GOLD,true)); legend.add(label("━ Best-known links / final route",12,TEAL,true));
        graphCard.add(legend,BorderLayout.SOUTH);
        JPanel arrays=new JPanel(new BorderLayout(0,8)); arrays.setBackground(Color.WHITE); arrays.setBorder(new EmptyBorder(12,12,12,12));
        arrays.add(label("LIVE ARRAY VALUES",14,NAVY,true),BorderLayout.NORTH);
        table.setRowHeight(32); table.getTableHeader().setReorderingAllowed(false); table.setFont(new Font("SansSerif",Font.PLAIN,14)); table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setDefaultRenderer(Object.class,new DefaultTableCellRenderer(){
            @Override public Component getTableCellRendererComponent(JTable t,Object value,boolean selected,boolean focus,int row,int col){
                Component c=super.getTableCellRendererComponent(t,value,selected,focus,row,col); setHorizontalAlignment(col==0?LEFT:CENTER);
                DijkstraTrace.Step s=trace==null?null:trace.get(index);
                boolean changed=s!=null && index>0 && (s.dist[row]!=trace.get(index-1).dist[row] || s.previous[row]!=trace.get(index-1).previous[row]);
                c.setBackground(s!=null && row==s.current?new Color(255,238,208):changed?new Color(233,248,242):row%2==0?Color.WHITE:BACK);
                c.setForeground(changed && (col==1||col==2)?new Color(8,115,88):NAVY); return c;
            }
        });
        arrays.add(new JScrollPane(table),BorderLayout.CENTER);
        JPanel key=new JPanel(new GridLayout(0,1,0,3)); key.setOpaque(false);
        key.add(label("dist[]: best known total time from the start",12,MUTED,false));
        key.add(label("previous[]: vertex we came from on that route",12,MUTED,false));
        key.add(label("visited[]: shortest time confirmed (True/False)",12,MUTED,false));
        key.add(label("∞ = not discovered yet    |    — = none",12,MUTED,false));
        arrays.add(key,BorderLayout.SOUTH);
        JSplitPane split=new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,graphCard,arrays); split.setResizeWeight(.58); split.setBorder(null); root.add(split,BorderLayout.CENTER);
        JPanel bottom=new JPanel(new BorderLayout(0,8)); bottom.setOpaque(false);
        explanation.setEditable(false); explanation.setLineWrap(true); explanation.setWrapStyleWord(true); explanation.setFont(new Font("SansSerif",Font.PLAIN,16)); explanation.setForeground(NAVY); explanation.setBorder(new EmptyBorder(9,12,9,12));
        JScrollPane notes=new JScrollPane(explanation); notes.setBorder(BorderFactory.createLineBorder(new Color(225,232,239))); bottom.add(notes,BorderLayout.CENTER);
        result.setFont(new Font("SansSerif",Font.BOLD,16)); result.setForeground(TEAL); bottom.add(result,BorderLayout.NORTH);
        JPanel nav=new JPanel(new FlowLayout(FlowLayout.RIGHT,9,3)); nav.setOpaque(false); nav.add(counter); nav.add(reset); nav.add(back); nav.add(play); nav.add(next);  bottom.add(nav,BorderLayout.SOUTH); root.add(bottom,BorderLayout.SOUTH);
        start.addActionListener(e->{if(!updating)runTrace();}); finish.addActionListener(e->{if(!updating)runTrace();});
        back.addActionListener(e->{stop();showStep(index-1);}); next.addActionListener(e->{stop();showStep(index+1);}); reset.addActionListener(e->{stop();showStep(0);});
        play.addActionListener(e->{if(timer.isRunning())stop();else{if(index==trace.size()-1)showStep(0);play.setText("Pause");timer.start();}});
        configure();
    }
    private static JLabel label(String text,int size,Color color,boolean bold){ JLabel l=new JLabel(text);l.setFont(new Font("SansSerif",bold?Font.BOLD:Font.PLAIN,size));l.setForeground(color);return l; }
    private void configure(){
        stop(); updating=true;
        active=DijkstraTrace.example(CampusGraph.sampleCampus());
        start.removeAllItems();finish.removeAllItems();
        for(int i=0;i<active.size();i++){start.addItem(active.vertex(i));finish.addItem(active.vertex(i));}
        start.setSelectedIndex(0);finish.setSelectedIndex(2);
        subtitle.setText("Practice graph: 3 original campus vertices. Choose any start and destination to begin.");
        updating=false;runTrace();
    }
    private void runTrace(){
        if(updating||start.getSelectedIndex()<0||finish.getSelectedIndex()<0)return;
        stop();source=start.getSelectedIndex();target=finish.getSelectedIndex();trace=new DijkstraTrace();active.shortestPath(source,target,trace);showStep(0);
    }
    private void showStep(int step){
        if(trace==null||step<0||step>=trace.size())return;index=step;DijkstraTrace.Step s=trace.get(index);
        model.setRowCount(0);for(int i=0;i<active.size();i++) model.addRow(new Object[]{active.vertex(i).code,s.dist[i]==DijkstraTrace.INF?"∞":String.valueOf(s.dist[i]),s.previous[i]<0?"—":active.vertex(s.previous[i]).code,s.visited[i]?"True":"False"});
        if(s.current>=0)table.scrollRectToVisible(table.getCellRect(s.current,0,true));else table.scrollRectToVisible(table.getCellRect(0,0,true));
        explanation.setText(explain(s));explanation.setCaretPosition(0);
        if(s.result!=null){StringBuilder path=new StringBuilder();for(int p:s.result.path){if(path.length()>0)path.append(" → ");path.append(active.vertex(p).code);}result.setText(s.result.reachable?"Shortest path: "+path+"  |  "+s.result.totalMinutes+" min":"No route exists.");}
        else result.setText("Start: "+active.vertex(source).code+"   |   Destination: "+active.vertex(target).code);
        counter.setText("Step "+(index+1)+" / "+trace.size()+"   ");back.setEnabled(index>0);next.setEnabled(index+1<trace.size());view.repaint();if(index==trace.size()-1)stop();
    }
    private String explain(DijkstraTrace.Step s){
        if(index==0) return "Start at " + active.vertex(source).code + ": walking time is 0 minutes. The other times are unknown (∞). No shortest times have been confirmed yet.";
        if(s.result!=null){
            if(!s.result.reachable) return "No route exists between these vertices.";
            StringBuilder path=new StringBuilder();
            for(int i=s.result.path.length-1;i>=0;i--){if(path.length()>0)path.append(" → ");path.append(active.vertex(s.result.path[i]).code);}
            return "Follow previous[] backwards: " + path + ". Reverse that order to get the shortest route (" + s.result.totalMinutes + " min).";
        }
        String code=active.vertex(s.current).code;
        if(s.current==target) return "Select " + code + " (" + s.dist[s.current] + " min), the destination. Its shortest time is now confirmed (visited = True). Stop searching.";
        StringBuilder text=new StringBuilder("Select " + code + " (" + s.dist[s.current] + " min), the smallest unconfirmed time. Mark it visited and check its neighbors. ");
        DijkstraTrace.Step before=trace.get(index-1);
        boolean changed=false;
        for(int i=0;i<active.size();i++) if(before.dist[i]!=s.dist[i]){
            changed=true;
            text.append(active.vertex(i).code).append(": ").append(s.dist[s.current]).append(" + ").append(active.weight(s.current,i)).append(" = ").append(s.dist[i]).append(" min");
            if(before.dist[i]==DijkstraTrace.INF)text.append(" (first known route). ");
            else text.append(" (better than ").append(before.dist[i]).append(" min; update previous). ");
        }
        if(!changed)text.append("No shorter route found.");
        return text.toString();
    }
    private void stop(){timer.stop();play.setText("Auto play");}
    public void pauseVisualization() { stop(); }
    private final class GraphView extends JPanel {
        GraphView(){setBackground(Color.WHITE);setPreferredSize(new Dimension(510,340));}
        @Override protected void paintComponent(Graphics raw){
            super.paintComponent(raw);if(active==null||trace==null)return;Graphics2D g=(Graphics2D)raw.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            DijkstraTrace.Step s=trace.get(index);int n=active.size();int[] x=new int[n],y=new int[n];int radius=28;
            int w=getWidth(),h=getHeight();
            x[0]=w/5;y[0]=h*2/3;x[1]=w/2;y[1]=Math.max(65,h/4);x[2]=w*4/5;y[2]=h*2/3;
            g.setFont(new Font("SansSerif",Font.BOLD,15));
            for(int a=0;a<n;a++)for(int b=a+1;b<n;b++){int weight=active.weight(a,b);if(weight<=0)continue;
                boolean highlighted=s.result==null&&(s.previous[a]==b||s.previous[b]==a);if(s.result!=null)for(int i=1;i<s.result.path.length;i++)if((s.result.path[i-1]==a&&s.result.path[i]==b)||(s.result.path[i-1]==b&&s.result.path[i]==a))highlighted=true;
                g.setColor(highlighted?TEAL:new Color(195,207,219));g.setStroke(new BasicStroke(highlighted?4:1.5f));g.drawLine(x[a],y[a],x[b],y[b]);
                {String text=weight+" min";int mx=(x[a]+x[b])/2,my=(y[a]+y[b])/2;int tw=g.getFontMetrics().stringWidth(text);g.setColor(Color.WHITE);g.fillRoundRect(mx-tw/2-4,my-11,tw+8,20,6,6);g.setColor(NAVY);g.drawString(text,mx-tw/2,my+4);}
            }
            for(int i=0;i<n;i++){boolean changed=index>0&&s.dist[i]!=trace.get(index-1).dist[i];g.setColor(i==s.current&&s.result==null?GOLD:s.visited[i]?TEAL:BLUE);g.fillOval(x[i]-radius,y[i]-radius,2*radius,2*radius);if(changed&&i!=s.current){g.setColor(GOLD);g.setStroke(new BasicStroke(3));g.drawOval(x[i]-radius-3,y[i]-radius-3,2*radius+6,2*radius+6);}
                if(i==source||i==target){g.setColor(NAVY);g.setStroke(new BasicStroke(2));g.drawOval(x[i]-radius-5,y[i]-radius-5,2*radius+10,2*radius+10);}
                g.setFont(new Font("SansSerif",Font.BOLD,15));g.setColor(Color.WHITE);center(g,active.vertex(i).code,x[i],y[i]+5);
                {g.setColor(NAVY);g.setFont(new Font("SansSerif",Font.BOLD,19));center(g,s.dist[i]==DijkstraTrace.INF?"∞":s.dist[i]+" min",x[i],y[i]-radius-13);g.setFont(new Font("SansSerif",Font.PLAIN,13));center(g,active.vertex(i).name,x[i],y[i]+radius+20);
                    if(i==source||i==target){g.setFont(new Font("SansSerif",Font.BOLD,11));center(g,i==source&&i==target?"START / DESTINATION":i==source?"START":"DESTINATION",x[i],y[i]+radius+36);}}
            }g.dispose();
        }
        private void center(Graphics2D g,String text,int x,int y){g.drawString(text,x-g.getFontMetrics().stringWidth(text)/2,y);}
    }
}
