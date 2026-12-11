'use strict';
// Array-based weighted undirected graph, ported from CampusGraph.java.
class Graph {
  constructor(data){this.vertices=data.vertices.map(v=>({...v}));this.matrix=Array.from({length:60},()=>Array(60).fill(0));for(const [a,b,w] of data.edges)this.addEdge(a,b,w);}
  get n(){return this.vertices.length;}
  addVertex(v){if(this.n>=60)throw Error('Maximum 60 vertices');if(!v.name.trim()||this.vertices.some(x=>x.code===v.code))throw Error('Invalid or duplicate vertex');this.vertices.push(v);return this.n-1;}
  addEdge(a,b,w){if(!Number.isInteger(a)||!Number.isInteger(b)||a<0||b<0||a>=this.n||b>=this.n||a===b||!Number.isInteger(w)||w<1)throw Error('Select two different vertices and a positive whole number of minutes.');this.matrix[a][b]=this.matrix[b][a]=w;}
  edges(){const r=[];for(let i=0;i<this.n;i++)for(let j=i+1;j<this.n;j++)if(this.matrix[i][j])r.push([i,j,this.matrix[i][j]]);return r;}
  cost(p){return p.slice(1).reduce((s,b,i)=>s+this.matrix[p[i]][b],0);}
  codes(p){return p.map(i=>this.vertices[i].code).join(' → ');}
  dijkstra(start,end,{trace=false,blockedV=[],blockedE=[]}={}){
    const n=this.n,dist=Array(n).fill(Infinity),prev=Array(n).fill(-1),visited=Array(n).fill(false),steps=[];let explored=0;
    const save=(current,title,message,path=[])=>{if(trace)steps.push({current,title,message,dist:[...dist],prev:[...prev],visited:[...visited],path:[...path]});};
    if(blockedV.includes(start)||blockedV.includes(end))return {path:[],cost:Infinity,explored,steps};
    dist[start]=0;save(-1,'Initialise arrays','Set the start distance to 0. Every other distance is ∞; previous is unset and visited is false.');
    for(let k=0;k<n;k++){let u=-1;for(let i=0;i<n;i++)if(!visited[i]&&!blockedV.includes(i)&&(u<0||dist[i]<dist[u]))u=i;
      if(u<0||!Number.isFinite(dist[u]))break;visited[u]=true;explored++;
      if(u===end){save(u,'Destination finalised',`${this.vertices[u].code} has the minimum confirmed distance: ${dist[u]} min.`);break;}
      const changes=[];for(let v=0;v<n;v++){const w=this.matrix[u][v];if(w&&!visited[v]&&!blockedV.includes(v)&&!blockedE.includes(`${Math.min(u,v)}:${Math.max(u,v)}`)&&dist[u]+w<dist[v]){changes.push(`${this.vertices[v].code}: ${Number.isFinite(dist[v])?dist[v]:'∞'} → ${dist[u]} + ${w} = ${dist[u]+w}`);dist[v]=dist[u]+w;prev[v]=u;}}
      save(u,`Visit ${this.vertices[u].code}`,changes.length?'Relax neighbours: '+changes.join('; '):'No shorter distances found.');}
    const path=[];if(Number.isFinite(dist[end]))for(let p=end;p!==-1;p=prev[p])path.unshift(p);
    save(path.length?end:-1,path.length?'Reconstruct shortest path':'No route',path.length?`Follow previous[] backwards and reverse: ${this.codes(path)} (${dist[end]} min).`:'No reachable vertices remain.',path);
    return {path,cost:dist[end],explored,steps};
  }
  bfs(start){const queue=Array(this.n),seen=Array(this.n).fill(false),done=Array(this.n).fill(false),order=[],steps=[],parent=Array(this.n).fill(-1);let front=0,rear=0;
    const save=(current,title,message,added=[])=>steps.push({current,title,message,queue:queue.slice(front,rear),seen:[...seen],visited:[...done],order:[...order],added,front,rear,prev:[...parent]});
    queue[rear++]=start;seen[start]=true;save(-1,'Initialise FIFO queue',`Enqueue ${this.vertices[start].code} and mark it discovered.`,[start]);
    while(front<rear){const u=queue[front++];done[u]=true;order.push(u);const added=[];for(let v=0;v<this.n;v++)if(this.matrix[u][v]&&!seen[v]){seen[v]=true;parent[v]=u;queue[rear++]=v;added.push(v);}save(u,`Dequeue ${this.vertices[u].code}`,`Visit ${this.vertices[u].code}. ${added.length?'Enqueue '+this.codes(added)+'.':'No undiscovered neighbours.'}`,added);}
    save(-1,'Traversal complete',`Queue empty. Visited ${order.length} vertices: ${this.codes(order)}.`);return {order,steps};
  }
  yen(start,end,k=8,trace=false){const first=this.dijkstra(start,end);if(!first.path.length)return {routes:[],steps:[{title:'No route',message:'The destination is unreachable.',path:[],routes:[],candidates:[]}]};const routes=[first],candidates=[],steps=[];
    const save=(title,message,path=[],root=[],spur=-1)=>{if(trace)steps.push({title,message,path:[...path],root:[...root],current:spur,routes:routes.map(r=>({...r})),candidates:[...candidates].sort(compareRoutes).map(r=>({...r}))});};
    save('First shortest path',`Dijkstra finds R1: ${this.codes(first.path)} (${first.cost} min).`,first.path);
    while(routes.length<Math.min(k,12)){const prev=routes.at(-1).path;for(let i=0;i<prev.length-1;i++){const root=prev.slice(0,i+1),blockedE=[];for(const r of routes)if(r.path.length>i+1&&root.every((v,j)=>r.path[j]===v)){const a=r.path[i],b=r.path[i+1];blockedE.push(`${Math.min(a,b)}:${Math.max(a,b)}`);}
      const spur=this.dijkstra(root.at(-1),end,{blockedV:root.slice(0,-1),blockedE});if(!spur.path.length){save(`Spur ${this.vertices[root.at(-1)].code}`,'No alternative spur path after blocking the shared-root edges.',[],root,root.at(-1));continue;}
      const path=root.slice(0,-1).concat(spur.path),candidate={path,cost:this.cost(path),explored:spur.explored};const duplicate=[...routes,...candidates].some(r=>samePath(r.path,path));if(!duplicate)candidates.push(candidate);save(`Spur ${this.vertices[root.at(-1)].code}`,`${duplicate?'Already known':'Add candidate'}: ${this.codes(path)} (${candidate.cost} min).`,path,root,root.at(-1));}
      if(!candidates.length)break;candidates.sort(compareRoutes);const best=candidates.shift();routes.push(best);save(`Accept R${routes.length}`,`Choose the lowest-cost remaining candidate: ${this.codes(best.path)} (${best.cost} min).`,best.path);}
    save('Ranked routes complete',`${routes.length} distinct simple routes, ordered by total walking time.`,routes.at(-1).path);return {routes,steps};
  }
}
function samePath(a,b){return a.length===b.length&&a.every((v,i)=>v===b[i]);}
function compareRoutes(a,b){if(a.cost!==b.cost)return a.cost-b.cost;if(a.path.length!==b.path.length)return a.path.length-b.path.length;for(let i=0;i<a.path.length;i++)if(a.path[i]!==b.path[i])return a.path[i]-b.path[i];return 0;}
function exampleGraph(algo){if(algo==='dijkstra'){const g=new Graph(CAMPUS),ids=['R01','J12','J09'].map(c=>g.vertices.findIndex(v=>v.code===c));return new Graph({vertices:ids.map((i,j)=>({...g.vertices[i],x:130+j*270,y:j===1?130:270})),edges:g.edges().filter(([a,b])=>ids.includes(a)&&ids.includes(b)).map(([a,b,w])=>[ids.indexOf(a),ids.indexOf(b),w])});}
 const nodes=algo==='bfs'?[['G01','Main Gate',75,220],['J01','Junction 01',205,220],['N01','Lakeside Park',345,95],['N02','Innovation Ctr',345,220],['J02','Junction 02',345,345],['A01','Academic Blk A',495,155],['C01','Central Library',495,310],['R02','Residence Beta',635,235]]:[['S','Main Gate',90,230],['A','Library',250,115],['B','Cafeteria',250,345],['C','Student Centre',470,115],['D','Faculty Block',470,345],['T','Residence Beta',680,230]];
 const edges=algo==='bfs'?[[0,1,2],[1,2,3],[1,3,4],[1,4,2],[2,5,5],[3,5,3],[4,5,4],[4,6,3],[5,7,4],[6,7,3]]:[[0,1,3],[0,2,4],[1,3,2],[2,4,2],[3,5,4],[4,5,3],[1,4,5],[2,3,4],[3,4,2]];
 return new Graph({vertices:nodes.map(([code,name,x,y])=>({code,name,x,y,destination:true})),edges});}
