/** Run with `java -cp out GraphTests` to check core CSC508 graph operations. */
public final class GraphTests {
    private static int checks=0;
    private static void verify(boolean valid,String test) {
        checks++;if(!valid) throw new AssertionError("FAIL: "+test);

    }
    private static int sum(CampusGraph graph,int[] path) {
        int sum=0;for(int i=1;i<path.length;i++)sum+=graph.weight(path[i-1],path[i]);return sum;
    }
    public static void main(String[] args) {
        CampusGraph g=CampusGraph.sampleCampus();
        verify(g.size()==32,"18 destination and 14 walkway vertices");
        verify(g.countEdges()>=40,"Campus contains a connected network of edges");
        for(int i=0;i<g.size();i++)for(int j=0;j<g.size();j++)
            verify(g.weight(i,j)==g.weight(j,i),"Symmetric edge "+i+","+j);
        for(int i=0;i<18;i++) for(int j=0;j<18;j++) {
            RouteResult route=g.shortestPath(i,j);
            verify(route.reachable,"Route exists "+i+" to "+j);
            verify(route.path.length>0 && route.path[0]==i && route.path[route.path.length-1]==j,"Correct endpoints "+i+" to "+j);
            verify(sum(g,route.path)==route.totalMinutes,"Route weight correct "+i+" to "+j);
        }
        // Independently cross-check Dijkstra against all-pairs Floyd-Warshall.
        final int INF=1_000_000;
        int[][] oracle=new int[g.size()][g.size()];
        for(int i=0;i<g.size();i++) for(int j=0;j<g.size();j++)
            oracle[i][j]=i==j?0:(g.weight(i,j)>0?g.weight(i,j):INF);
        for(int k=0;k<g.size();k++) for(int i=0;i<g.size();i++)
            for(int j=0;j<g.size();j++)
                if(oracle[i][k]+oracle[k][j]<oracle[i][j])
                    oracle[i][j]=oracle[i][k]+oracle[k][j];
        for(int i=0;i<18;i++) for(int j=0;j<18;j++)
            verify(g.shortestPath(i,j).totalMinutes==oracle[i][j],
                    "Dijkstra matches Floyd-Warshall optimal result "+i+","+j);
        verify(g.shortestPath(0,0).totalMinutes==0,"Same-vertex route has zero minutes");
        verify(g.breadthFirstSearch(0).length==g.size(),"BFS reaches every default vertex");
        int isolated=g.addVertex(new CampusLocation("X01","New Building","Other",500,500,true,true));
        verify(!g.shortestPath(0,isolated).reachable,"Isolated location correctly has no route");
        g.addEdge(0,isolated,7);
        verify(g.shortestPath(0,isolated).totalMinutes==7,"Add edge enables new route");
        verify(g.weight(isolated,0)==7,"Adding an undirected edge sets both directions");
        g.addEdge(0,isolated,5);
        verify(g.weight(isolated,0)==5,"Existing edge can be updated");
        boolean rejected=false;
        try{g.addEdge(0,isolated,-2);}catch(IllegalArgumentException e){rejected=true;}
        verify(rejected,"Negative walking times rejected");
        rejected=false;
        try{g.addVertex(new CampusLocation("X01","Duplicate","Other",1,1,true,true));}
        catch(IllegalArgumentException e){rejected=true;}
        verify(rejected,"Duplicate vertex codes rejected");
        CampusGraph example=DijkstraTrace.example(CampusGraph.sampleCampus());
        DijkstraTrace trace=new DijkstraTrace();
        RouteResult demo=example.shortestPath(0,2,trace);
        verify(trace.size()==5,"Teaching example has five trace steps");
        verify(trace.get(0).dist[0]==0 && trace.get(0).dist[2]==DijkstraTrace.INF,"Initial distances");
        verify(trace.get(1).dist[2]==5 && trace.get(1).previous[2]==0,"Direct route discovered");
        verify(trace.get(2).dist[2]==4 && trace.get(2).previous[2]==1,"Relaxation improves 5 to 4");
        verify(demo.totalMinutes==4 && demo.path.length==3 && demo.path[1]==1,"Teaching result");
        verify(trace.get(3).visited[2] && trace.get(4).result==demo,"Destination finalized then reconstructed");
        int[][] expected={{0,1,4},{1,0,3},{4,3,0}};
        for(int a=0;a<3;a++) for(int b=0;b<3;b++){
            DijkstraTrace t=new DijkstraTrace(); RouteResult r=example.shortestPath(a,b,t);
            verify(r.reachable && r.totalMinutes==expected[a][b],"Selectable practice route "+a+","+b);
            verify(t.get(t.size()-1).result==r && r.path[0]==a && r.path[r.path.length-1]==b,"Practice trace endpoints");
        }
        for(int a=0;a<g.size();a++) for(int b=0;b<g.size();b++) {
            DijkstraTrace t=new DijkstraTrace(); RouteResult traced=g.shortestPath(a,b,t), normal=g.shortestPath(a,b);
            verify(traced.reachable==normal.reachable && traced.totalMinutes==normal.totalMinutes && java.util.Arrays.equals(traced.path,normal.path),"Trace matches normal route");
        }
        CampusGraph disconnected=new CampusGraph(); disconnected.addVertex(g.vertex(0));disconnected.addVertex(g.vertex(1));
        DijkstraTrace noRoute=new DijkstraTrace();disconnected.shortestPath(0,1,noRoute);
        verify(!noRoute.get(noRoute.size()-1).result.reachable,"Trace handles unreachable route");
        System.out.println("ALL "+checks+" CHECKS PASSED.");
    }
}
