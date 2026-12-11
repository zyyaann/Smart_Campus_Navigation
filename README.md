# Smart Campus Navigation — CSC508

One browser-based campus experience combining the two supplied Java Swing projects, with a new landing page and a 3D route walkthrough.

## Run immediately

1. Extract the ZIP (keep its folder structure intact).
2. Double-click `index.html` to open the browser application. No installation, internet connection, external API or database is needed. Alternatively, open the entire folder in VS Code and use Live Server, or run `python -m http.server 8000` and open `http://localhost:8000/`.
3. On the home screen select **Campus map**, **Algorithm visualiser**, or **3D campus walk**.

A separate single-file HTML edition is also provided outside this ZIP for quick local demonstrations. The multi-file project is recommended for editing or publishing.

## Features

- Map: original Java2D campus artwork rendered as a clean background, with clickable SVG pins, zoom/pan, Dijkstra shortest route and up to 12 Yen alternatives, graph layers, adjacency matrix, BFS traversal, search, add vertex / add or update edge, and sample reset.
- Visualiser: BFS FIFO queue, Dijkstra arrays (`dist`, `previous`, `visited`) and Yen candidate / accepted routes. Original teaching graph topologies and weights are retained; switch to the full campus graph to demonstrate algorithms on the same graph used by navigation. Step forward/back, autoplay, restart and scrub. Each algorithm retains its presentation step when switching tabs.
- 3D walk: four chibi avatars, start and destination, ranked route, smooth cornering and articulated gait, and 12 camera presets (rear, front, left, right, character orbit; first-person forward, left, right and behind; aerial, top-down and building detail). Drag horizontally/vertically to look around, scroll to zoom, or use the on-screen camera buttons. Building labels, a searchable directory of all 32 structures and four landmarks, mini-map, and fullscreen mode improve clarity. Amber highlights the remaining route and teal the completed route; the exact chosen graph route is preserved. Simulation duration is compressed, with a comfortable lower bound based on route length. No external libraries are required.

## Publish a website on GitHub Pages

1. Create a new public GitHub repository (e.g. `smart-campus-navigation`).
2. Upload the **contents** of this extracted folder to the repository root. In particular `index.html`, `style.css`, `data.js`, `algorithms.js`, `app.js`, `scene.js`, and the `assets` directory must be together at the root. The `java-source` and `tests` folders can optionally be included for coursework.
3. In the repository open **Settings → Pages**, choose **Deploy from a branch**, select `main` and `/ (root)`, then Save.
4. When GitHub Pages reports the deployment is live, open the URL displayed there. It normally has the form `https://YOUR-USERNAME.github.io/smart-campus-navigation/`. This is an example URL, not a deployed site.

No build process, Node server, Java applet or Java runtime is needed for the hosted browser edition.

## Original Java edition (for coursework)

The supplied Swing source is preserved in `java-source/src/`. The newer trace-enabled CampusGraph from the visualiser project replaces the duplicate older file; it has the same original campus data and route logic. `CampusLauncher.java` opens the original map and teaching visualisers and links to the new browser 3D page. The child windows use DISPOSE_ON_CLOSE so closing either does not exit the launcher. The 3D mode is not a native Swing renderer, and edits made in the desktop edition are not synchronised with the browser edition.

Windows: open `java-source` in VS Code, then run `run.bat` (PowerShell: `.\run.bat`). JDK 17+ recommended. macOS/Linux: `./run.sh`. To run tests after compiling: `java -cp out GraphTests`.

## Browser source files

| File | Responsibility |
| --- | --- |
| `index.html` | Landing page and three feature screens |
| `style.css` | Responsive campus UI design |
| `data.js` | 32 original vertices and 53 undirected weighted edges extracted from CampusGraph.java |
| `algorithms.js` | Array adjacency matrix, Dijkstra, BFS and actual Yen K-shortest simple paths with trace snapshots |
| `app.js` | Navigation, map, graph editor and visualiser |
| `scene.js` | 3D projection, campus buildings, route animation, cameras and mini-map |
| `assets/campus.png` | Original Java2D campus drawing without route overlays |
| `tests/graph.test.cjs` | Independent web graph checks (Node.js) |

Run web graph tests from the project root using `node tests/graph.test.cjs` (4,336 graph checks). Run `node tests/scene.test.cjs` for the renderer geometry, labels, camera presets, and route endpoints (uses a lightweight mocked canvas). Java sources and their original test suite are preserved. The visual renderer was also smoke-tested with an off-screen canvas; this edition has not been browser-deployed.

## Scope and design decisions

The UiTM Kampus Tapah scene is an illustrative schematic model, not a surveyed or official campus map. Walking times are illustrative. The 3D world is stylised, with simplified building footprints adapted to provide clear walking space; it is not a photorealistic model. All four first-person presets intentionally hide the avatar, and the character automatically follows the route rather than being manually steerable. The 3D experience uses one selected character at a time. Browser graph edits remain in memory for the current page session. The original Java teaching Yen visualiser enumerates its small example via DFS as supplied; the browser visualiser instead executes real Yen spur-path iterations on the same example graph. No public site has been published from this environment.
