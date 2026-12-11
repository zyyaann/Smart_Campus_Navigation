# Smart Campus Navigation and Route Planner Using Graph

A **complete, runnable Java Swing application** for a CSC508 Data Structures group project. The illustrative UiTM Kampus Tapah model is drawn directly using Java2D: no blurry image files, Maps API, internet, database, or external libraries are required.

## Features implemented

- Detailed, zoomable campus map (roads, roundabouts, parking, academic buildings, cafeteria, sports field, dormitories, lakeside, vegetation, and pedestrian paths).
- **Click one map pin** to select a starting location, then **click a second pin** to calculate and highlight the shortest route automatically.
- Alternative dropdown selection + **Find Shortest Route** button.
- Weighted, undirected graph implemented from scratch with a 60 × 60 adjacency matrix, currently holding **32 vertices: 18 selectable destinations and 14 walkway junctions**.
- Dijkstra shortest-path calculation using primitive arrays, with total illustrative walking time, route description, and highlighted path on the map.
- Breadth-First Search (BFS) using a manually implemented array queue. Its full traversal sequence is displayed in a dialog.
- Adjacency matrix viewer with horizontal and vertical scrolling.
- Show/hide graph edges, junction vertices, and edge weights.
- Add a new vertex: click **+ Add vertex**, click the map, enter a name and category. New locations start unconnected.
- Add or update an undirected weighted edge: **+ Add edge**, choose two vertices and a walking time. Test with the newly added vertex.
- Search for places by code, category, or name; swap start/destination; clear the route; reset sample data.
- Zoom using mouse wheel or +/- buttons, pan by dragging, or click **Fit**.

**Data disclaimer:** All locations, graphic paths and walking times are fictional and illustrative. The broad organization was informed by the supplied UiTM Tapah plan (north entrance, central academic core, facilities, and two residential wings), but this is **not a real UiTM Tapah navigation map**. The numeric weights are examples for demonstrating shortest-path logic, not measured travel times.

## Start in VS Code (Windows)

1. Extract the ZIP and open the **Smart_Campus_Navigation_Full** folder in VS Code (not just an individual `.java` file).
2. Ensure a JDK is installed. In the VS Code terminal, run `java -version` and `javac -version`.
3. **Easiest:** double-click `run.bat` in File Explorer. It compiles and starts the application, bypassing VS Code language-server issues.
4. Or use VS Code's Terminal > New Terminal and run these commands from the project folder:

```powershell
mkdir out
javac -encoding UTF-8 -d out src/CampusLocation.java src/RouteResult.java src/CampusGraph.java src/CampusMapPanel.java src/SmartCampusNavigator.java src/GraphTests.java
java -cp out SmartCampusNavigator
```

> `mkdir out` is only needed once. If PowerShell says the directory exists, skip it. For the earlier Oracle Java extension error `UNC path is missing sharename`, the built-in VS Code terminal or `run.bat` avoids that extension's Run button. You do not need to reinstall Java if these terminal commands work.

On Linux/macOS, run the same `javac` and `java` commands in a terminal (after `mkdir -p out`).

## Recommended demo steps

1. Open the app and **Fit** to show the entire fictional campus.
2. Click **Main Gate (G01)** on the map. See green **S** selection.
3. Click **Residence Beta (R02)** on the map. See red **D**, blue highlighted route, and **16 min** sample result.
4. Turn on **Graph edges**, **Weights** and **Junctions** to reveal the actual graph and illustrative edge weights.
5. Click **Adjacency matrix**, point out vertices, symmetric nonzero edges and zero values.
6. Use **BFS traversal** (start point remains G01) and explain the array-based queue's visitation order.
7. Click **+ Add vertex**, click a blank area, name it `Innovation Hub`. At first, attempting to find a route to it shows **No route** because it has no edge.
8. Click **+ Add edge**; connect `Innovation Hub` to a nearby walkway junction, weight 2. Route planning now succeeds.
9. Use **Reset sample** if you want the original graph for the next presenter.

## Code structure

| File | Purpose |
| --- | --- |
| `src/CampusLocation.java` | Data fields for each Graph vertex: code, name, type, map x/y position, selectable/junction. |
| `src/CampusGraph.java` | Adjacency matrix; add vertex, add edge, Dijkstra, BFS; initializes 32 vertices and 53 edges. |
| `src/RouteResult.java` | Shortest-path result: reachable, ordered path, total illustrative minutes. |
| `src/CampusMapPanel.java` | Java2D rendering of the fictional map, cursor selection, overlay route, zoom/pan, pin clicks. |
| `src/SmartCampusNavigator.java` | Desktop UI, panels, selectors, dialogs, event handlers and integration. |
| `src/GraphTests.java` | Automated checks for undirected edges, Dijkstra, BFS, isolated vertices, validation. |
| `screenshots/` | App previews used in presentations and the report. |

## Testing

Run:

```powershell
java -cp out GraphTests
```

The automated suite checks more than **2,300 conditions**, including all named-pair routes against an independently computed Floyd-Warshall shortest-distance oracle. No external test libraries needed.

### UI click smoke test (optional)

To demonstrate that the actual map's mouse event handlers select two pins:

```powershell
java -cp out SmartCampusNavigator --simulate-clicks=G01:R02
```

It opens the GUI, sends two mouse press/release events to the map's pin coordinates, checks the result, and prints a pass message in the terminal. (It deliberately leaves the GUI open.)

## Important scope / limitations

- Destinations and sample edge weights are held **in memory** and reset on restart; persistence is not implemented.
- The map is schematic and fictional, not a measured campus walking map.
- You can **add vertices and edges**, and inspect the graph; there is no delete operation because the Graph assignment does not require deletion.
- Every edge is undirected and has a strictly positive whole-minute weight; Dijkstra therefore applies.
- The matrix is allocated for 60 vertices, while the default sample graph has 32.
- BFS also visits walkway junctions, which is expected because they are Graph vertices.
- Only CSC508-relevant operations are prioritized; no authentication, database, GPS, or online mapping.
