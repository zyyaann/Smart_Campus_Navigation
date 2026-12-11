# CSC508 — Combined Graph Algorithm Presentation Visualizer

A **single Java Swing presentation window** combining the three visualizations supplied by your group: BFS, Dijkstra, and Yen's K-shortest simple-path examples.

## Start in VS Code (Windows)

1. Extract this ZIP and open **the extracted folder** in VS Code.
2. Install a JDK (17 or newer recommended), check `java -version` and `javac -version`.
3. Run **`run.bat`** from File Explorer (or the terminal) to compile and open the application. This also avoids depending on VS Code's Run button if the Oracle Java extension reports a UNC-path error.

Or open the VS Code terminal in this directory and run:

```powershell
.\run.bat
```

For macOS/Linux use `./run.sh`.

Main class: **`GraphAlgorithmPresentation`**. No external libraries, database or assets required.

## Tabs and keys

| Tab | Contents from the original files |
| --- | --- |
| **01 BFS** | The original BFS level-by-level graph, array-based FIFO queue, trace table and Previous / Next / Auto Play / Reset actions. |
| **02 Dijkstra** | The original three-vertex campus practice graph, actual shortest-path trace, `dist[]`, `previous[]`, `visited[]` array table, start/destination selectors, and Previous / Next / Auto Play / Restart. |
| **03 Yen's Algorithm** | The original `NoExplanation` graph and Routes / Candidates display, with its full Next / Previous sequence including the 12 example simple paths. No explanation or code panels. |

Click a tab in the **top navigation bar**, or press **Ctrl+1** (BFS), **Ctrl+2** (Dijkstra) and **Ctrl+3** (Yen).

Each tab *keeps its current presentation step* when you leave it and return. BFS/Dijkstra auto-play pauses when you switch away. The different sample graphs and edge weights are **preserved as supplied**; tabs are not recalculating a single shared graph.

## Source files

- `src/GraphAlgorithmPresentation.java` — **new** shared window, navigation and consistent header/footer.
- `src/BFSVisualizer.java` — original BFS logic/steps/queue and drawings, adapted only from a `JFrame` to an embedded `JPanel`. A keyboard guard keeps its left/right keys from affecting other tabs.
- `src/DijkstraVisualizer.java` — original Dijkstra display/step/trace logic, adapted from `JDialog` to embedded `JPanel`. The obsolete “Back to campus” button was removed because tabs now handle navigation.
- `src/NoExplanation.java` — user's original Yen presentation steps, route drawing and calculated 12 examples, adapted from `JFrame` to embedded `JPanel`.
- `src/CampusGraph.java`, `src/DijkstraTrace.java`, `src/CampusLocation.java`, `src/RouteResult.java` — unchanged dependency classes supplied with the Dijkstra project.
- `src/GraphTests.java` — the supplied automated tests for `CampusGraph`.

**Important algorithm distinction:** The provided Yen *teaching visualizer* enumerates the 12 simple paths in its small six-vertex example using DFS, to illustrate all possible options. The main campus project's `CampusGraph.alternativePaths(...)` implements the K-shortest simple-path logic. This merging task **does not change** either implementation.

## Test

`test_graph.bat` runs the original `GraphTests` suite. On the merged project, the test suite produced **ALL 3444 CHECKS PASSED**.

The combined window was also run and checked in a virtual graphical display: each tab appeared, its Next button advanced, selected steps persisted after switching, R10 displayed in Yen, and BFS/Dijkstra auto-play stopped when switching tabs.

## Presentation flow

1. Open **BFS**, demonstrate queue/traversal step-by-step.
2. Click **Dijkstra**, demonstrate `dist[]`, `previous[]`, `visited[]` while advancing steps.
3. Click **Yen's Algorithm**, explain route candidates and advance through the ranked routes.

The three visualizations use different illustrative graphs and therefore should **not** be compared as if they were outputs from the same network.
