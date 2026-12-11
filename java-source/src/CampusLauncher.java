import javax.swing.*;import java.awt.*;import java.nio.file.*;
/** Desktop launcher for the two original Swing apps and the browser-based 3D edition. */
public class CampusLauncher {
    public static void main(String[] args){SwingUtilities.invokeLater(()->{
        JFrame f=new JFrame("Smart Campus Navigation | CSC508");f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        JPanel p=new JPanel(new GridLayout(0,1,12,12));p.setBorder(BorderFactory.createEmptyBorder(30,30,30,30));
        JLabel title=new JLabel("Smart Campus Navigation",SwingConstants.CENTER);title.setFont(new Font("SansSerif",Font.BOLD,24));p.add(title);
        JButton map=new JButton("Campus map and route planner");map.addActionListener(e->SmartCampusNavigator.main(new String[0]));p.add(map);
        JButton visual=new JButton("BFS, Dijkstra and Yen visualisers");visual.addActionListener(e->new GraphAlgorithmPresentation().setVisible(true));p.add(visual);
        JButton walk=new JButton("3D campus walkthrough (opens browser)");walk.addActionListener(e->{try{Path file=Path.of("../index.html").toAbsolutePath().normalize();if(!Files.isRegularFile(file))file=Path.of("index.html").toAbsolutePath().normalize();if(!Files.isRegularFile(file))throw new Exception("Cannot find index.html. Keep the extracted project structure intact.");Desktop.getDesktop().browse(java.net.URI.create(file.toUri().toASCIIString()+"#walk"));}catch(Exception ex){JOptionPane.showMessageDialog(f,ex.getMessage()+"\nOpen index.html in your browser manually.");}});p.add(walk);
        JLabel note=new JLabel("CSC508 · Graph data structures and algorithms",SwingConstants.CENTER);p.add(note);f.setContentPane(p);f.setSize(540,360);f.setLocationRelativeTo(null);f.setVisible(true);
    });}
}
