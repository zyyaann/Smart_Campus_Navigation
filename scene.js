'use strict';
// Dependency-free software 3D renderer: world-space geometry, perspective camera,
// near-plane clipping, depth-sorted faces and articulated walking avatar.
const cvs=$('scene'), ctx=cvs.getContext('2d'), mini=$('miniMap'), mc=mini.getContext('2d');
const avatarNames=['Aina','Adam','Mira','Ray'],shirts=['#42ae9c','#659cda','#c18ac6','#e7a450'],skins=['#f4c9a4','#c78c66','#f4d0af','#d9a17b'];
let track=[],trackEnds=[],trackLength=0,gaitDistance=0,gaitBlend=0,walkVelocity=0,camState=null,camMode=null,simTime=0,poseLast=0;
let walkRoutes=[],walkRouteIndex=0,walkPath=[],walkCost=0,elapsed=0,walking=false,walkDone=false,avatar=0,orbit=-0.62,orbitDistance=1550,walkLast=0,walkHeading=0,walkPos={x:766,z:73},walkSegments=[],totalSeconds=0;
const mapImg=new Image();mapImg.src='assets/campus.png';mapImg.onload=()=>{if(currentPage==='walk')renderScene();};
function setupWalk(s=0,e=13,r=0,provided=null){if(s>=graph.n||e>=graph.n){s=0;e=13;}options('walkStart',graph,true,s);options('walkEnd',graph,true,e);walkRoutes=provided||graph.yen(s,e,12).routes;const select=$('walkChoice');select.replaceChildren();walkRoutes.forEach((v,i)=>select.append(el('option',{value:i},`R${i+1} · ${v.cost} min${i===0?' · shortest':''}`)));walkRouteIndex=Math.min(r,Math.max(0,walkRoutes.length-1));select.value=walkRouteIndex;loadWalkRoute();}
// Smooth graph corners locally, keeping all navigation anchored to the actual route.
const clamp=(v,a,b)=>Math.min(b,Math.max(a,v)),mix=(a,b,t)=>a+(b-a)*t;
const sm=(t)=>{t=clamp(t,0,1);return t*t*(3-2*t);};
const angleDiff=(a,b)=>Math.atan2(Math.sin(b-a),Math.cos(b-a));
function makeTrack(){
 track=[];trackEnds=[];trackLength=0;
 const nodes=walkPath.map(i=>({x:graph.vertices[i].x,z:graph.vertices[i].y}));
 const add=(p)=>{if(track.length){const q=track.at(-1),d=Math.hypot(p.x-q.x,p.z-q.z);if(d<.0001)return;trackLength+=d;}track.push({...p,d:trackLength});};
 if(!nodes.length)return;
 add(nodes[0]);trackEnds.push(0);
 for(let i=1;i<nodes.length-1;i++){
  const a=nodes[i-1],b=nodes[i],c=nodes[i+1],l1=Math.hypot(b.x-a.x,b.z-a.z),l2=Math.hypot(c.x-b.x,c.z-b.z),r=Math.min(7,l1*.21,l2*.21);
  if(!r){add(b);trackEnds.push(trackLength);continue;}
  const p={x:mix(b.x,a.x,r/l1),z:mix(b.z,a.z,r/l1)},q={x:mix(b.x,c.x,r/l2),z:mix(b.z,c.z,r/l2)};
  add(p);
  for(let j=1;j<=10;j++){const t=j/10,u=1-t;add({x:u*u*p.x+2*u*t*b.x+t*t*q.x,z:u*u*p.z+2*u*t*b.z+t*t*q.z});if(j===5)trackEnds.push(trackLength);}
 }
 if(nodes.length>1){add(nodes.at(-1));trackEnds.push(trackLength);}
}
function trackPoint(d){
 if(!track.length)return walkPos;
 d=clamp(d,0,trackLength);let l=0,h=track.length-1;
 while(l<h){const m=(l+h)>>1;if(track[m].d<d)l=m+1;else h=m;}
 const a=track[Math.max(0,l-1)],b=track[l],t=(d-a.d)/(b.d-a.d||1);
 return {x:mix(a.x,b.x,t),z:mix(a.z,b.z,t)};
}
function easeDistance(t){
 if(totalSeconds<=0)return 0;
 const ramp=Math.min(.8,totalSeconds*.24),base=totalSeconds-ramp;
 const e=t<ramp?t*t/(2*ramp):t>totalSeconds-ramp?base-(totalSeconds-t)**2/(2*ramp):t-ramp/2;
 return clamp(e/base,0,1)*trackLength;
}
function loadWalkRoute(){
 walking=false;walkDone=false;elapsed=0;gaitDistance=0;gaitBlend=0;walkVelocity=0;camState=null;
 walkPath=walkRoutes[walkRouteIndex]?.path||[];walkCost=walkRoutes[walkRouteIndex]?.cost||0;
 makeTrack();totalSeconds=trackLength>0?Math.max(walkCost*2.8,trackLength/43+1):walkCost*2.8;
 if(walkPath.length){walkPos=trackPoint(0);const q=trackPoint(Math.min(10,trackLength));if(trackLength>0)walkHeading=Math.atan2(q.x-walkPos.x,q.z-walkPos.z);}
 updateWalkPosition(0,true);$('begin').disabled=!walkPath.length;$('pause').disabled=true;$('pause').textContent='Pause';renderScene();
}
function updateWalkPosition(dt=0,snap=false){
 if(!walkPath.length){$('walkStatus').textContent='No route available. Choose connected locations.';$('currentStop').textContent='No route';$('nextStop').textContent='';$('progressBar').style.width='0%';return;}
 const d=easeDistance(elapsed),old=walkPos;walkPos=trackPoint(d);gaitDistance=d;
 const p=trackPoint(d-5),q=trackPoint(d+8);
 if(Math.hypot(q.x-p.x,q.z-p.z)>.01){const desired=Math.atan2(q.x-p.x,q.z-p.z);walkHeading=snap?desired:walkHeading+angleDiff(walkHeading,desired)*(1-Math.exp(-dt*12));}
 walkVelocity=dt?Math.hypot(walkPos.x-old.x,walkPos.z-old.z)/dt:0;
 const progress=totalSeconds?elapsed/totalSeconds:(walkDone?1:0),i=Math.min(walkPath.length-1,Math.max(0,(trackEnds.findIndex((v,j)=>j>0&&d<v-.01)<0?walkPath.length-2:trackEnds.findIndex((v,j)=>j>0&&d<v-.01)-1)));
 const a=graph.vertices[walkPath[i]],b=graph.vertices[walkPath[Math.min(i+1,walkPath.length-1)]];
 $('progressBar').style.width=`${Math.min(100,progress*100)}%`;
 $('walkStatus').textContent=`${avatarNames[avatar]} · ${Math.round(progress*100)}% complete · ${Math.max(0,walkCost*(1-progress)).toFixed(1)} illustrative min remaining`;
 $('currentStop').textContent=walkDone?'Arrived at '+graph.vertices[walkPath.at(-1)].name:'From '+a.name;
 $('nextStop').textContent=walkDone?'Journey complete':walkPath.length===1?'Start and destination are the same':'Next: '+b.name;
}
function suspendWalk(){if(walking){walking=false;$('pause').textContent='Resume';}}
$('walkStart').onchange=$('walkEnd').onchange=()=>setupWalk(+$('walkStart').value,+$('walkEnd').value);$('walkChoice').onchange=()=>{walkRouteIndex=+$('walkChoice').value;loadWalkRoute();};$('avatars').onclick=e=>{const b=e.target.closest('[data-avatar]');if(!b)return;avatar=+b.dataset.avatar;document.querySelectorAll('#avatars button').forEach(x=>x.classList.toggle('selected',x===b));updateWalkPosition();renderScene();};$('begin').onclick=()=>{if(!walkPath.length)return;loadWalkRoute();walkDone=totalSeconds===0;walking=!walkDone;$('pause').disabled=walkDone;$('pause').textContent='Pause';updateWalkPosition();renderScene();};$('pause').onclick=()=>{if(walkDone||!walkPath.length)return;walking=!walking;$('pause').textContent=walking?'Pause':'Resume';};$('resetWalk').onclick=loadWalkRoute;
// Camera presets share orbit / free-look controls. The route itself is never modified.
let viewYaw=0,viewPitch=0,viewZoom=1,focusIndex=0,orbitDrag=null;
const modes=['follow','front','left','right','character','pov','povLeft','povRight','povBack','aerial','top','inspect'];
const isPOV=m=>m.startsWith('pov'),isOverview=m=>m==='aerial'||m==='top';
const isOrbit=m=>isOverview(m)||m==='inspect';
function resetCamera(){
 viewYaw=0;viewPitch=0;viewZoom=1;camState=null;renderScene();
}
function setCamera(mode){
 if(!modes.includes(mode))return;
 $('camera').value=mode;resetCamera();
 $('camLabel').textContent=$('camera').selectedOptions[0].text.toUpperCase();
 document.querySelectorAll('[data-view]').forEach(b=>{
  const selected=b.dataset.view===mode||(b.dataset.view==='pov'&&isPOV(mode));
  b.classList.toggle('active',selected);b.setAttribute('aria-pressed',String(selected));
 });
 $('viewHint').textContent=isPOV(mode)?'FIRST PERSON · DRAG TO LOOK AROUND':mode==='inspect'?'BUILDING DETAIL · DRAG TO ORBIT':isOverview(mode)?'CAMPUS VIEW · DRAG TO ROTATE':'THIRD PERSON · DRAG TO ORBIT';
}
function rotateView(amount){viewYaw+=amount;camState=null;renderScene();}
function tiltView(amount){viewPitch=clamp(viewPitch+amount,-.65,.65);camState=null;renderScene();}
function zoomView(amount){viewZoom=clamp(viewZoom*amount,.55,2.25);camState=null;renderScene();}
$('camera').onchange=()=>setCamera($('camera').value);
$('showLabels').onchange=renderScene;
$('showMini').onchange=()=>{mini.hidden=!$('showMini').checked;renderScene();};
document.querySelectorAll('[data-view]').forEach(b=>b.onclick=()=>setCamera(b.dataset.view));
$('lookLeft').onclick=()=>rotateView(Math.PI/6);$('lookRight').onclick=()=>rotateView(-Math.PI/6);
$('tiltUp').onclick=()=>tiltView(.13);$('tiltDown').onclick=()=>tiltView(-.13);
$('zoom3In').onclick=()=>zoomView(1.2);$('zoom3Out').onclick=()=>zoomView(1/1.2);$('resetView').onclick=resetCamera;
const scenePanel=cvs.closest('.scene-panel');
function updateExpand(){const active=document.fullscreenElement===scenePanel||scenePanel?.classList.contains('expanded');$('fullscreen3D').textContent=active?'⛶ Close':'⛶ Expand';camState=null;renderScene();}
$('fullscreen3D').onclick=async()=>{
 if(document.fullscreenElement===scenePanel){await document.exitFullscreen();return;}
 if(scenePanel.classList.contains('expanded')){scenePanel.classList.remove('expanded');updateExpand();return;}
 try{if(scenePanel.requestFullscreen){await scenePanel.requestFullscreen();return;}}catch{}
 scenePanel.classList.add('expanded');updateExpand();
};
document.addEventListener('fullscreenchange',updateExpand);
document.addEventListener('keydown',e=>{if(e.key==='Escape'&&scenePanel?.classList.contains('expanded')){scenePanel.classList.remove('expanded');updateExpand();}});
cvs.onpointerdown=e=>{orbitDrag={x:e.clientX,y:e.clientY,yaw:viewYaw,pitch:viewPitch};cvs.setPointerCapture(e.pointerId);};
cvs.onpointermove=e=>{if(!orbitDrag)return;viewYaw=orbitDrag.yaw+(e.clientX-orbitDrag.x)*.008;viewPitch=clamp(orbitDrag.pitch+(e.clientY-orbitDrag.y)*.006,-.65,.65);camState=null;renderScene();};
cvs.onpointerup=cvs.onpointercancel=()=>orbitDrag=null;
cvs.onwheel=e=>{e.preventDefault();zoomView(e.deltaY<0?1.1:1/1.1);};
const V=(x,y,z)=>({x,y,z}),sub=(a,b)=>V(a.x-b.x,a.y-b.y,a.z-b.z),dot=(a,b)=>a.x*b.x+a.y*b.y+a.z*b.z,cross=(a,b)=>V(a.y*b.z-a.z*b.y,a.z*b.x-a.x*b.z,a.x*b.y-a.y*b.x),norm=a=>{const l=Math.hypot(a.x,a.y,a.z)||1;return V(a.x/l,a.y/l,a.z/l);};
let eye,forward,right,up,focal,W,H,projectionOffsetX=0,projectionOffsetY=0,faces=[];
function camera(){
 const mode=$('camera').value,heading=walkHeading,bob=Math.sin(gaitDistance/24*Math.PI*4)*.42*gaitBlend;
 let target,desired;
 if(isOverview(mode)){
  const angle=(mode==='top'?0:-.62)+viewYaw,tilt=clamp((mode==='top'?1.52:.85)+viewPitch,.24,1.56);
  target=V(750,0,535);const r=(mode==='top'?1510:1570)/viewZoom;
  desired=V(target.x+Math.sin(angle)*Math.cos(tilt)*r,Math.sin(tilt)*r,target.z+Math.cos(angle)*Math.cos(tilt)*r);
 }else if(mode==='inspect'){
  const q=allLocations()[focusIndex]||allLocations()[0],angle=-.62+viewYaw,tilt=clamp(.63+viewPitch,.22,1.30);
  target=V(q.x,q.h*.48,q.z);const r=Math.max(100,Math.hypot(q.w||80,q.d||80,q.h||25)*1.75)/viewZoom;
  desired=V(q.x+Math.sin(angle)*Math.cos(tilt)*r,target.y+Math.sin(tilt)*r,q.z+Math.cos(angle)*Math.cos(tilt)*r);
 }else if(isPOV(mode)){
  const offset={pov:0,povLeft:Math.PI/2,povRight:-Math.PI/2,povBack:Math.PI}[mode],a=heading+offset+viewYaw;
  desired=V(walkPos.x,29+bob,walkPos.z);
  target=V(walkPos.x+Math.sin(a)*100,desired.y+Math.tan(viewPitch)*100-3,walkPos.z+Math.cos(a)*100);
 }else{
  const offset={follow:Math.PI,front:0,left:Math.PI*.45,right:-Math.PI*.45,character:Math.PI*.72}[mode]||0,a=heading+offset+viewYaw;
  const r=(mode==='character'?73:mode==='front'?72:mode==='follow'?88:77)/viewZoom;
  desired=V(walkPos.x+Math.sin(a)*r,Math.max(16,42+viewPitch*65)+bob,walkPos.z+Math.cos(a)*r);
  const ahead=mode==='follow'?24:0;
  target=V(walkPos.x+Math.sin(heading)*ahead,18,walkPos.z+Math.cos(heading)*ahead);
  // Pull the camera in and above nearby blocks to avoid the view entering a wall.
  if(blocks.length){const focus=V(walkPos.x,25,walkPos.z);
   if(blocks.some(b=>rayHitsBlock(desired,focus,b,2))){
    for(let i=0;i<8;i++){desired=V(mix(desired.x,focus.x,.15),desired.y+5,mix(desired.z,focus.z,.15));if(!blocks.some(b=>rayHitsBlock(desired,focus,b,2)))break;}
   }
  }
 }
 const now=performance.now(),dt=clamp((now-(camState?.time||now))/1000,0,.12),alpha=1-Math.exp(-dt*(isPOV(mode)?14:8));
 const blend=(a,b,t)=>V(mix(a.x,b.x,t),mix(a.y,b.y,t),mix(a.z,b.z,t));
 if(!camState||camMode!==mode||isOrbit(mode))camState={eye:desired,target,time:now};
 else camState={eye:blend(camState.eye,desired,alpha),target:blend(camState.target,target,alpha),time:now};
 camMode=mode;eye=camState.eye;forward=norm(sub(camState.target,eye));right=norm(cross(forward,V(0,1,0)));up=cross(right,forward);
 const fit=Math.min(W/1500,H/1070);
 if(isOverview(mode)){
  // Frame the entire campus at 1× even after rotation, then allow deliberate zoom.
  const baseEye=V(camState.target.x+(eye.x-camState.target.x)*viewZoom,camState.target.y+(eye.y-camState.target.y)*viewZoom,camState.target.z+(eye.z-camState.target.z)*viewZoom);
  let minx=Infinity,maxx=-Infinity,miny=Infinity,maxy=-Infinity;
  for(const x of [0,1500])for(const z of [0,1070])for(const y of [0,55]){
   const q=sub(V(x,y,z),baseEye),depth=Math.max(1,dot(q,forward));
   const px=dot(q,right)/depth,py=dot(q,up)/depth;minx=Math.min(minx,px);maxx=Math.max(maxx,px);miny=Math.min(miny,py);maxy=Math.max(maxy,py);
  }
  focal=Math.min(fit*(mode==='top'?1450:1420),W*.88/((maxx-minx)||1),H*.82/((maxy-miny)||1));projectionOffsetX=-(minx+maxx)*focal/2;projectionOffsetY=(miny+maxy)*focal/2;
 }else{projectionOffsetX=0;projectionOffsetY=0;focal=mode==='inspect'?Math.min(W,H)*1.05:Math.min(W,H)*(isPOV(mode)?viewZoom*.91:1.05);}
 const north=V(0,0,-1),screenAngle=Math.atan2(dot(north,right),dot(north,up));$('compassNeedle').style.transform='rotate('+screenAngle+'rad)';
}
function camPoint(p){const q=sub(p,eye);return V(dot(q,right),dot(q,up),dot(q,forward));}
function project(p){return {x:W/2+projectionOffsetX+p.x*focal/p.z,y:H/2+projectionOffsetY-p.y*focal/p.z};}
function polygon(points,color,outline=null,layer='object',order=null){let a=points.map(camPoint),clipped=[];const near=3;for(let i=0;i<a.length;i++){const p=a[i],q=a[(i+1)%a.length],pin=p.z>=near,qin=q.z>=near;if(pin)clipped.push(p);if(pin!==qin){const t=(near-p.z)/(q.z-p.z);clipped.push(V(p.x+(q.x-p.x)*t,p.y+(q.y-p.y)*t,near));}}if(clipped.length<3)return;const projected=clipped.map(project);const depth=clipped.reduce((sum,p)=>sum+p.z,0)/clipped.length;if(projected.every(p=>p.x<0)||projected.every(p=>p.x>W)||projected.every(p=>p.y<0)||projected.every(p=>p.y>H))return;const face={points:projected,color,outline,depth:order??depth};if(layer==='ground')drawFace(face);else faces.push(face);}
const fogCache=new Map();
function fogColor(col,depth){
 if(depth<=280||isOverview($('camera').value)||!/^#[0-9a-f]{6}$/i.test(col))return col;
 const a=Math.floor(clamp((depth-280)/1150,0,.52)*20)/20,key=col+':'+a;
 if(fogCache.has(key))return fogCache.get(key);
 const c='#'+[216,225,213].map((x,i)=>Math.round(mix(parseInt(col.slice(1+i*2,3+i*2),16),x,a)).toString(16).padStart(2,'0')).join('');
 fogCache.set(key,c);return c;
}
function drawFace(f){ctx.beginPath();f.points.forEach((p,i)=>i?ctx.lineTo(p.x,p.y):ctx.moveTo(p.x,p.y));ctx.closePath();const col=fogColor(f.color,f.depth);ctx.fillStyle=col;ctx.fill();if(f.outline){ctx.strokeStyle=f.outline==='mesh'?col:f.outline;ctx.lineWidth=f.outline==='mesh'?.48:.75;ctx.stroke();}}
function shade(hex,k){const h=hex.replace('#','');if(h.length!==6)return hex;return '#'+[0,2,4].map(i=>Math.round(Math.min(255,parseInt(h.slice(i,i+2),16)*k)).toString(16).padStart(2,'0')).join('');}
function groundRect(x,z,w,d,col,y=0){polygon([V(x,y,z),V(x+w,y,z),V(x+w,y,z+d),V(x,y,z+d)],col,null,'ground');}
function road(a,b,width,color,y=1){const dx=b.x-a.x,dz=b.y-a.y,len=Math.hypot(dx,dz)||1,nx=-dz/len*width/2,nz=dx/len*width/2;polygon([V(a.x+nx,y,a.y+nz),V(b.x+nx,y,b.y+nz),V(b.x-nx,y,b.y-nz),V(a.x-nx,y,a.y-nz)],color,null,'ground');}
function groundDisc(x,z,rx,rz,color,y=.5){const pts=Array.from({length:28},(_,i)=>{const a=i*Math.PI/14;return V(x+Math.cos(a)*rx,y,z+Math.sin(a)*rz);});polygon(pts,color,null,'ground');}
function box(x,z,w,d,h,col,y=0,rot=0){const cs=Math.cos(rot),sn=Math.sin(rot),p=(xx,yy,zz)=>V(x+xx*cs+zz*sn,y+yy,z-xx*sn+zz*cs),a=p(-w/2,0,-d/2),b=p(w/2,0,-d/2),c=p(w/2,0,d/2),dd=p(-w/2,0,d/2),A=p(-w/2,h,-d/2),B=p(w/2,h,-d/2),C=p(w/2,h,d/2),D=p(-w/2,h,d/2);polygon([a,b,B,A],shade(col,.82));polygon([b,c,C,B],shade(col,.93));polygon([c,dd,D,C],shade(col,.72));polygon([dd,a,A,D],shade(col,.88));polygon([A,B,C,D],shade(col,1.1));}
// Footprints from CampusMapPanel.java, adapted to a stylised miniature 3D scene.
const buildings=[[445,396,140,84,38,'#87c8c4'],[420,545,148,85,63,'#92b6d3'],[415,684,154,86,58,'#92b6d3'],[835,401,194,83,76,'#92b6d3'],[828,552,177,86,60,'#b6b4d6'],[713,690,160,88,45,'#87c8c4'],[1022,571,169,90,62,'#92b6d3'],[1029,741,169,89,68,'#92b6d3'],[652,885,111,84,33,'#87c8c4'],[394,881,158,95,49,'#b6b4d6'],[990,205,170,85,63,'#92b6d3'],[1231,433,89,80,38,'#dfbc86'],[401,781,93,45,28,'#b4c7cc'],[1124,398,100,48,25,'#b4c7cc'],[840,284,101,42,28,'#b4c7cc'],[1021,864,94,44,28,'#b4c7cc'],[526,882,71,58,25,'#b4c7cc'],[626,729,73,48,25,'#b4c7cc'],[990,120,93,56,28,'#b4c7cc'],[1090,120,91,56,28,'#b4c7cc']];
for(const [x,z] of [[99,803],[180,795],[105,900],[190,920],[271,923],[255,773],[1272,717],[1350,734],[1280,792],[1370,816],[1270,898],[1358,914]])buildings.push([x,z,57,37,34,'#e4b66f']);
const buildingNames=[
 'Cafeteria','Science Block A','Science Block B','Campus Library','Administration','Student Centre','Business Faculty','Computing Faculty','Health Clinic','Grand Hall','Innovation Centre','Surau','Workshops','Service Building','Lab Annex','Studios','Arts Block','Lecture Block','Lab 1','Lab 2',
 'Alpha · A1','Alpha · A2','Alpha · A3','Alpha · A4','Alpha · A5','Alpha · A6','Beta · B1','Beta · B2','Beta · B3','Beta · B4','Beta · B5','Beta · B6'
];
const mainBlocks=12;
const otherLandmarks=[
 {name:'Main Gate',x:766,z:73,h:45},
 {name:'Lakeside Park',x:515,z:205,h:4},
 {name:'Sports Complex',x:203,z:462,h:4},
 {name:'Botanical Garden',x:910,z:946,h:9}
];
function allLocations(){
 const source=blocks.length?blocks:buildingLayout();
 return source.map(([x,z,w,d,h,col],i)=>({name:buildingNames[i],x,z,w,d,h,primary:i<mainBlocks,index:i})).concat(otherLandmarks.map((q,i)=>({...q,w:85,d:70,primary:true,index:100+i})));
}
function renderDirectory(){
 const search=$('buildingSearch').value.toLowerCase().trim(),list=$('buildingDirectory');list.replaceChildren();
 allLocations().forEach((q,i)=>{if(!q.name.toLowerCase().includes(search))return;
  const button=el('button',{type:'button',class:i===focusIndex&&$('camera').value==='inspect'?'active':''},q.name+' ↗');
  button.onclick=()=>{focusIndex=i;setCamera('inspect');renderDirectory();};list.append(button);
 });
}
function pointSeg(x,z,a,b){const dx=b.x-a.x,dz=b.y-a.y,t=Math.max(0,Math.min(1,((x-a.x)*dx+(z-a.y)*dz)/(dx*dx+dz*dz||1)));return Math.hypot(x-a.x-t*dx,z-a.y-t*dz);}
// Move/shrink decorative blocks slightly where graph walkways would intersect.
function buildingLayout(){return buildings.map(([x,z,w,d,h,col])=>{const cx=x+w/2,cz=z+d/2;let best=null;for(const scale of [.8,.65,.5,.35]){const ww=w*scale,dd=d*scale;for(const [ox,oz] of [[0,0],[0,-45],[-45,0],[45,0],[0,45],[-45,-45],[45,-45],[-45,45],[45,45]]){const xx=cx+ox,zz=cz+oz;const clearance=Math.min(...graph.edges().map(([a,b])=>pointSeg(xx,zz,graph.vertices[a],graph.vertices[b])));if(clearance>Math.hypot(ww,dd)/2+12){best=[xx,zz,ww,dd,h,col];break;}}if(best)break;}return best||[cx,cz,w*.3,d*.3,h*.7,col];});}
let cachedGraph=null,cachedEdgeSignature='',blocks=[],trees=[],benches=[],shrubs=[];
function rebuildDecor(){const sig=JSON.stringify(graph.edges());if(cachedGraph===graph&&sig===cachedEdgeSignature)return;cachedGraph=graph;cachedEdgeSignature=sig;blocks=buildingLayout();trees=[];benches=[];shrubs=[];let seed=508;const rand=()=>{seed=(seed*1664525+1013904223)>>>0;return seed/4294967296;};for(let i=0;i<240;i++){const x=55+rand()*1390,z=85+rand()*925;if((x>365&&x<735&&z>120&&z<315)||(x>120&&x<292&&z>383&&z<545))continue;if(graph.edges().some(([a,b])=>pointSeg(x,z,graph.vertices[a],graph.vertices[b])<25)||blocks.some(([bx,bz,w,d])=>Math.abs(x-bx)<w/2+13&&Math.abs(z-bz)<d/2+13))continue;trees.push([x,z,13+rand()*17]);}
 const clear=(x,z,r)=>!graph.edges().some(([a,b])=>pointSeg(x,z,graph.vertices[a],graph.vertices[b])<r+11)&&!blocks.some(([bx,bz,w,d])=>Math.abs(x-bx)<w/2+r&&Math.abs(z-bz)<d/2+r);
 for(let i=0;i<120;i++){const x=65+rand()*1370,z=80+rand()*910;if((x>370&&x<650&&z>130&&z<280)||(x>130&&x<272&&z>390&&z<540))continue;if(clear(x,z,5))shrubs.push([x,z,3+rand()*4]);}
 for(const [a,b] of graph.edges()){const p=graph.vertices[a],q=graph.vertices[b],dx=q.x-p.x,dz=q.y-p.y,len=Math.hypot(dx,dz);if(len<65||rand()>.44)continue;const x=(p.x+q.x)/2-dz/len*18,z=(p.y+q.y)/2+dx/len*18;if(clear(x,z,4))benches.push([x,z,Math.atan2(-dz,dx)]);}
}
// Low-poly rounded shapes with directional daylight, instead of rigid cuboid limbs.
const sun=norm(V(-.65,1,.35));
function litFace(points,col){
 let n=norm(cross(sub(points[1],points[0]),sub(points[2],points[0])));
 const center=points.reduce((a,p)=>V(a.x+p.x/points.length,a.y+p.y/points.length,a.z+p.z/points.length),V(0,0,0));
 if(dot(n,sub(eye,center))<=0)return;
 polygon(points,shade(col,.77+.28*Math.max(0,dot(n,sun))+.05*Math.max(0,n.y)),'mesh');
}
function rounded(center,rx,ry,rz,col,yaw=0,sides=10,rings=6){
 const cs=Math.cos(yaw),sn=Math.sin(yaw),p=(j,i)=>{const a=Math.PI*j/rings-Math.PI/2,b=i*2*Math.PI/sides;const x=Math.cos(a)*Math.cos(b)*rx,z=Math.cos(a)*Math.sin(b)*rz;return V(center.x+x*cs+z*sn,center.y+Math.sin(a)*ry,center.z-x*sn+z*cs);};
 for(let j=0;j<rings;j++)for(let i=0;i<sides;i++){
  const a=p(j,i),b=p(j,i+1),c=p(j+1,i+1),d=p(j+1,i);
  // Ordered with outward normal, avoiding degenerate pole triangles.
  if(j===0)litFace([a,d,c],col);else if(j===rings-1)litFace([a,d,b],col);else litFace([a,d,c,b],col);
 }
}
function limb(a,b,r1,r2,col,sides=8){
 const axis=norm(sub(b,a)),u=norm(cross(axis,Math.abs(axis.y)>.9?V(1,0,0):V(0,1,0))),v=cross(axis,u);
 const at=(p,r,i)=>{const t=i*2*Math.PI/sides;return V(p.x+r*(u.x*Math.cos(t)+v.x*Math.sin(t)),p.y+r*(u.y*Math.cos(t)+v.y*Math.sin(t)),p.z+r*(u.z*Math.cos(t)+v.z*Math.sin(t)));};
 for(let i=0;i<sides;i++)litFace([at(a,r1,i),at(a,r1,i+1),at(b,r2,i+1),at(b,r2,i)],col);
}
function castShadow(x,z,rx,rz){groundDisc(x+rx*.33,z-rz*.18,rx*1.18,rz*1.08,'rgba(57,79,59,.10)',.7);}
const facadeColors={'#87c8c4':'#a8d9d0','#92b6d3':'#b3d3e8','#b6b4d6':'#d9cce9','#dfbc86':'#f0d3a5','#b4c7cc':'#c4d9da','#e4b66f':'#f0c9a1'};
function visibleSphere(x,y,z,r){
 const v=camPoint(V(x,y,z));return v.z+r>3&&Math.abs(v.x)*focal<(v.z+r)*W/2+r*focal&&Math.abs(v.y)*focal<(v.z+r)*H/2+r*focal;
}
function drawBuilding(b){
 const [x,z,w,d,h,raw]=b,col=facadeColors[raw]||raw;
 if(!visibleSphere(x,h/2,z,Math.hypot(w,d,h)*.57))return;
 box(x,z,w+3,d+3,2,'#a4aaa1');
 const panels=[
 {p:(u,v)=>V(x-w/2+u,2+v,z-d/2),l:w,n:V(0,0,-1)},
 {p:(u,v)=>V(x+w/2,2+v,z-d/2+u),l:d,n:V(1,0,0)},
 {p:(u,v)=>V(x+w/2-u,2+v,z+d/2),l:w,n:V(0,0,1)},
 {p:(u,v)=>V(x-w/2,2+v,z+d/2-u),l:d,n:V(-1,0,0)}
 ];
 for(const {p,l,n} of panels){
  const middle=p(l/2,h/2);if(dot(n,sub(eye,middle))<=0)continue;
  const depth=camPoint(middle).z,face=(u,v,ww,hh,c,bias)=>polygon([p(u,v),p(u+ww,v),p(u+ww,v+hh),p(u,v+hh)],c,null,'object',depth-bias);
  face(0,0,l,h,shade(col,.83+.20*Math.max(0,dot(n,sun))),0);
  const rows=Math.max(1,Math.floor((h-8)/15)),cols=Math.max(1,Math.floor(l/15)),gap=l/(cols+1);
  for(let j=0;j<rows;j++){
   const y=6+j*15;if(y+8>h)break;
   face(0,y-2,l,.65,shade(col,.79),.005);
   for(let i=1;i<=cols;i++){const xx=i*gap-4.1;
    face(xx-.65,y-.65,9.5,9.1,'#9daba8',.012);face(xx,y,8.2,7.8,'#566f75',.02);
    face(xx+.65,y+4.8,6.9,2.2,'#a0b3b1',.03);face(xx+3.8,y,.45,7.8,'#a5b2af',.035);
   }
  }
  if(l>27){face(l/2-3.6,0,7.2,11,'#526966',.05);face(l/2-4.4,11,8.8,1.3,'#958f7e',.06);}
 }
 box(x,z,w+2,d+2,3,shade(col,1.1),h+2);
 box(x,z,w*.33,d*.29,6,shade(col,.93),h+5);
 if(w>42&&d>32){ // low roof parapets and a small skylight
  const roof='#e9f3ef';box(x,z-d*.45,w*.90,2,3,roof,h+5);box(x,z+d*.45,w*.90,2,3,roof,h+5);
  box(x-w*.45,z,2,d*.9,3,roof,h+5);box(x+w*.45,z,2,d*.9,3,roof,h+5);
  box(x+w*.30,z-d*.19,w*.18,d*.18,1.8,'#80b7c6',h+5);
 }
}
function drawTree(x,z,h){
 const dist=Math.hypot(x-eye.x,z-eye.z);if(!visibleSphere(x,h/2,z,h*.85))return;
 limb(V(x,0,z),V(x,h*.76,z),2.4,1.2,'#817660',6);
 // Broad layered canopy, varied naturally by location.
 const c=['#519f72','#71af70','#8bbd73','#4b956f'][Math.abs(Math.floor(x+z))%4],r=h*.37;
 rounded(V(x,h*.76,z),r*1.15,r,r,c,0,8,4);if(dist>430)return;
 rounded(V(x-r*.42,h*.68,z+r*.30),r*.81,r*.76,r*.80,shade(c,.92),0,7,4);
 rounded(V(x+r*.43,h*.93,z-r*.18),r*.73,r*.74,r*.71,shade(c,1.08),0,7,4);
}
function drawBench(x,z,a){
 if(!visibleSphere(x,3,z,12))return;
 const cs=Math.cos(a),sn=Math.sin(a),p=(u,v)=>({x:x+u*cs+v*sn,z:z-u*sn+v*cs});
 for(const u of [-5,5]){const b=p(u,0);box(b.x,b.z,1.4,3,3.4,'#59645e',0,a);}
 box(x,z,13,4,1.0,'#9f8464',3.4,a);const b=p(0,-1.9);box(b.x,b.z,13,1,3.5,'#9d856b',4.7,a);
}
// Sculpted chibi mascot: larger head, compact limbs, rounded shoes, distinct hair and bag.
function mascotHead(p,skin,hair,cy){
 const N=28,R=10;
 const pos=(lat,i)=>{const a=i*Math.PI*2/N;return p(5.5*Math.cos(lat)*Math.cos(a),cy+5.75*Math.sin(lat),5*Math.cos(lat)*Math.sin(a));};
 const boundary=i=>{const a=i*Math.PI*2/N,s=Math.sin(a);return .02+Math.max(0,s)*.31-Math.max(0,-s)*.82;};
 for(let band=0;band<2;band++){
  const col=band?hair:skin;
  const point=(j,i)=>{const b=boundary(i),lat=band?mix(b,Math.PI/2,j/R):mix(-Math.PI/2,b,j/R);return pos(lat,i);};
  for(let j=0;j<R;j++)for(let i=0;i<N;i++){
   const a=point(j,i),b=point(j,i+1),c=point(j+1,i+1),d=point(j+1,i);
   if(!band&&j===0)litFace([a,d,c],col);else if(band&&j===R-1)litFace([a,d,b],col);else litFace([a,d,c,b],col);
  }
 }
}
function drawAvatar(){
 if(isPOV($('camera').value)||!walkPath.length)return;
 const {x,z}=walkPos,a=walkHeading,cs=Math.cos(a),sn=Math.sin(a),phase=gaitDistance/24*Math.PI*2,m=gaitBlend;
 const bob=(1-Math.cos(phase*2))*.42*m+Math.sin(simTime*2.3)*.18*(1-m),sway=Math.sin(phase)*.42*m,lean=.55*m;
 const p=(xx,yy,zz)=>V(x+xx*cs+zz*sn,yy,z-xx*sn+zz*cs);
 const shirt=shirts[avatar],skin=skins[avatar],pants=['#405f64','#486587','#66516d','#6c6253'][avatar],hair=['#514037','#49372a','#754c43','#4c3932'][avatar],shoe=['#f7f6ea','#f1f5fc','#f8ecf8','#f8f1e7'][avatar],bag=['#e4a76e','#7bbfb0','#a1b7e2','#7699b3'][avatar];
 groundDisc(x,z,7.5,5.2,'rgba(42,76,56,.15)',2.3);groundDisc(x+2,z-1,9,6,'rgba(47,76,50,.075)',2.35);
 for(const side of [-1,1]){
  const ph=phase+(side===1?Math.PI:0),cycle=((ph/(Math.PI*2))%1+1)%1;
  let travel,lift;
  if(cycle<.62){travel=mix(7.44,-7.44,cycle/.62);lift=0;}
  else{const t=(cycle-.62)/.38;travel=mix(-7.44,7.44,sm(t));lift=Math.sin(Math.PI*t)*2.7;}
  const hip=p(side*2.35+sway*.4,12.4+bob,0),foot=p(side*2.45,2.1+lift*m,travel*m*.92);
  const knee=p(side*2.4+sway*.2,7.1+bob*.4+lift*m*.3,travel*m*.42+1.0*m+lift*m*.25);
  limb(hip,knee,2.1,1.8,pants,10);rounded(knee,1.83,1.8,1.8,pants,a,10,5);limb(knee,foot,1.8,1.35,pants,10);
  rounded(p(side*2.45,1.6+lift*m,travel*m*.92+1),2.0,1.5,3.0,shoe,a,12,6);
  rounded(p(side*2.45,.6+lift*m,travel*m*.92+1),2.04,.48,3.0,'#a2a8aa',a,10,4);
 }
 rounded(p(sway*.5,12.5+bob,0),4.5,2.7,3.0,pants,a,14,7);
 rounded(p(sway,17.4+bob,lean),5.2,5.5,3.45,shirt,a,16,9);
 for(const side of [-1,1]){
  const sw=-Math.sin(phase+(side===1?Math.PI:0))*3.4*m;
  const shoulder=p(side*4.9+sway,20.0+bob,lean),elbow=p(side*5.8+sway,16+bob,sw*.6+lean*.5),wrist=p(side*5.7+sway,12.8+bob,sw+1.15*m);
  rounded(shoulder,2.05,2.3,2.0,shirt,a,10,6);limb(shoulder,elbow,1.95,1.35,shirt,10);
  rounded(elbow,1.35,1.3,1.3,skin,a,10,5);limb(elbow,wrist,1.2,.99,skin,10);
  rounded(wrist,1.35,1.45,1.2,skin,a,12,6);
 }
 rounded(p(sway,22.7+bob,lean),1.65,2.2,1.6,skin,a,12,6);
 const head=(xx,yy,zz)=>p(sway+xx,yy+bob,zz+lean*.5),cy=28.3;
 mascotHead(head,skin,hair,cy);
 // Unique silhouettes: Aina's bob, Mira's bun, Adam/Ray's tidy fringe.
 if(avatar===0){for(const side of [-1,1])rounded(head(side*4.4,27.4,-1.9),1.55,3.6,2.0,hair,a,12,7);}
 if(avatar===2){rounded(head(1.5,34.0,-2.05),2.8,2.6,2.7,hair,a,14,8);rounded(head(1.5,33.0,-1.9),2.6,.35,2.5,'#e29ca2',a,12,5);}
 if(avatar===1||avatar===3){rounded(head(-1.9,32.7,2.55),3.2,1.2,2.45,hair,a+.17,14,8);}
 const frontVisible=dot(V(sn,0,cs),sub(eye,head(0,cy,0)))>0.1;
 for(const side of [-1,1]){
  rounded(head(side*5.43,27.2,.12),.72,1.1,.9,skin,a,10,6);
  if(frontVisible){
   const blinking=(simTime%4.7)>.0&&(simTime%4.7)<.15,eyeh=blinking?.15:1.03;
   rounded(head(side*1.95,28.45,4.72),.82,eyeh,.42,'#34404a',a,12,8);
   if(!blinking)rounded(head(side*1.95-.16,28.8,5.08),.24,.3,.16,'#ffffff',a,8,5);
   rounded(head(side*3.13,26.68,4.20),.87,.40,.18,'#eaa39d',a,10,5);
  }
 }
 if(frontVisible){
  rounded(head(0,27.1,5.03),.39,.53,.37,skin,a,9,6);
  const lip='#a85f62';for(let i=0;i<6;i++){const t=i/5;rounded(head(mix(-1.03,1.03,t),25.9-.42*Math.sin(Math.PI*t),4.73),.24,.16,.12,lip,a,7,4);}
 }
 // A little rounded bookbag and matching shoulder straps.
 rounded(p(sway,17.7+bob,-3.7+lean),4.05,4.6,2.3,bag,a,16,9);
 rounded(p(sway,16.0+bob,-5.62+lean),3.03,1.65,.66,shade(bag,1.12),a,14,7);
 rounded(p(sway,20.6+bob,-5.18+lean),2.8,.25,.4,'#fff1d8',a,12,5);
 for(const side of [-1,1])limb(p(sway+side*3,21.5+bob,lean+1.08),p(sway+side*2.65,14.6+bob,lean+2.35),.5,.5,shade(bag,.82),8);
}
function drawSky(){
 if(isOverview($('camera').value)){ctx.fillStyle='#abd2b2';ctx.fillRect(0,0,W,H);return;}
 const sky=ctx.createLinearGradient(0,0,0,H);sky.addColorStop(0,'#70bde8');sky.addColorStop(.47,'#c7effb');sky.addColorStop(1,'#fff5d9');ctx.fillStyle=sky;ctx.fillRect(0,0,W,H);
 if(isOverview($('camera').value))return;
 // Sunlight and fluffy clouds, softly drifting against the horizon.
 const horizon=H/2+focal*forward.y/Math.max(.1,Math.hypot(forward.x,forward.z));
 const sunX=W*.79,sunY=Math.max(20,horizon-115),glow=ctx.createRadialGradient(sunX,sunY,2,sunX,sunY,115);
 glow.addColorStop(0,'rgba(255,250,207,.9)');glow.addColorStop(1,'rgba(255,250,207,0)');ctx.fillStyle=glow;ctx.fillRect(0,0,W,H);
 for(let i=0;i<5;i++){const cx=((W*.13+i*W*.235+simTime*1.6+W)% (W+150))-65,cy=22+i%2*22;ctx.fillStyle='rgba(255,255,255,.88)';ctx.beginPath();for(let j=0;j<5;j++){const xx=cx+j*13,yy=cy+Math.abs(j-2)*3;ctx.moveTo(xx+22,yy);ctx.ellipse(xx,yy,22,10+10*(1-Math.abs(j-2)/3),0,0,Math.PI*2);}ctx.fill();}
 // Draw distant hills before campus geometry. Ground covers the foot of each hill.
 for(let layer=0;layer<2;layer++){
  ctx.fillStyle=layer?'#a4c8ae':'#a9cdd0';ctx.beginPath();ctx.moveTo(0,H);
  for(let i=0;i<=40;i++){const x=W*i/40,y=horizon+7-(18+layer*13)*(.65+.35*Math.sin(i*.62+layer*2+walkHeading*.9))-(10+layer*5)*Math.sin(i*.27+walkHeading);ctx.lineTo(x,y);}
  ctx.lineTo(W,H);ctx.closePath();ctx.fill();
 }
}
function rayHitsBlock(a,b,block,margin=0){
 const [x,z,w,d,h]=block,mins=[x-w/2-margin,-margin,z-d/2-margin],maxs=[x+w/2+margin,h+7+margin,z+d/2+margin],origin=[a.x,a.y,a.z],delta=[b.x-a.x,b.y-a.y,b.z-a.z];let low=0,high=1;
 for(let k=0;k<3;k++){if(Math.abs(delta[k])<1e-6){if(origin[k]<mins[k]||origin[k]>maxs[k])return false;}else{let a=(mins[k]-origin[k])/delta[k],b=(maxs[k]-origin[k])/delta[k];if(a>b)[a,b]=[b,a];low=Math.max(low,a);high=Math.min(high,b);if(low>high)return false;}}
 return high>.001&&low<.985;
}
function drawLocationLabels(){
 if($('showLabels').checked===false)return;
 const mode=$('camera').value,aerial=isOverview(mode),items=[];
 const push=(name,x,z,h,primary,index)=>{
  const world=V(x,h+5,z),p=camPoint(world);if(p.z<6)return;
  if(!aerial&&blocks.some((b,i)=>i!==index&&rayHitsBlock(eye,world,b)))return;
  const q=project(p);if(q.x<-35||q.x>W+35||q.y<-30||q.y>H-18)return;
  // In close walking views, only show the readable forward landmarks. Aerial labels fit around each roof.
  if(!aerial&&p.z>950)return;
  items.push({name,x:q.x,y:q.y,depth:p.z,primary,index});
 };
 blocks.forEach(([x,z,w,d,h],i)=>push(buildingNames[i],x,z,h+9,i<mainBlocks,i));
 otherLandmarks.forEach((q,i)=>push(q.name,q.x,q.z,q.h,true,100+i));
 // A label for any new destination the user added through the original graph editor.
 graph.vertices.slice(CAMPUS.vertices.length).filter(v=>v.destination).forEach((v,i)=>push(v.name,v.x,v.y,14,true,200+i));
 const dest=mode==='inspect'?allLocations()[focusIndex]?.name:graph.vertices[walkPath.at(-1)]?.name;
 items.sort((a,b)=>(b.name===dest)-(a.name===dest)||(+b.primary)-(+a.primary)||a.depth-b.depth);
 const used=[{x:0,y:0,w:Math.min(W*.65,310),h:80},{x:W-100,y:0,w:100,h:285},{x:0,y:H-40,w:235,h:40}];
 if($('showMini').checked)used.push({x:W-Math.max(120,W*.18)-20,y:H-Math.max(95,W*.13)-20,w:Math.max(120,W*.18)+20,h:Math.max(95,W*.13)+20});
 const font=aerial?clamp(W/100,9,12):clamp(W/70,11,15),h=font+9,margin=5;
 if(walkPath.length&&!isPOV(mode)){
  const top=camPoint(V(walkPos.x,38,walkPos.z)),foot=camPoint(V(walkPos.x,0,walkPos.z));
  if(top.z>3&&foot.z>3){const t=project(top),f=project(foot);if(aerial)used.push({x:t.x-32,y:t.y-21,w:64,h:24});else{const w=Math.min(180,Math.max(30,Math.abs(f.y-t.y)*.38));used.push({x:t.x-w/2,y:t.y-3,w,h:Math.max(20,f.y-t.y+4)});}}
 }
 const intersects=(r,o)=>r.x<o.x+o.w+3&&r.x+r.w+3>o.x&&r.y<o.y+o.h+2&&r.y+r.h+2>o.y;
 for(const item of items){
  let name=item.name;if(aerial&&item.index>=20&&item.index<32)name=name.split(' · ')[1];
  ctx.font=(item.primary?'700 ':'600 ')+font+'px system-ui';const w=ctx.measureText(name).width+14;
  const tries=[[0,-h-8],[0,-h*2-9],[0,8],[-w/2-8,-h-6],[w/2+8,-h-6],[0,-h*3-10],[0,h+10],[-w/2-12,h/2],[w/2+12,h/2],[0,-h*4],[0,h*2]];
  if(aerial){for(let ring=1;ring<=5;ring++)for(let k=0;k<8;k++){const a=k*Math.PI/4;tries.push([Math.cos(a)*ring*24,Math.sin(a)*ring*22-h]);}}
  let rect=null;for(const [dx,dy] of tries){const r={x:clamp(item.x-w/2+dx,margin,W-w-margin),y:clamp(item.y+dy,margin,H-h-margin),w,h};if(!used.some(o=>intersects(r,o))){rect=r;break;}}
  if(!rect)continue;
  used.push(rect);const target=item.name===dest,anchorX=clamp(item.x,rect.x+5,rect.x+w-5),anchorY=rect.y+rect.h/2;
  ctx.strokeStyle=target?'#d58b39':'#527787b3';ctx.lineWidth=1.05;ctx.beginPath();ctx.moveTo(item.x,item.y);ctx.lineTo(anchorX,anchorY);ctx.stroke();
  ctx.fillStyle=target?'#f1a949':'#4d8193';ctx.beginPath();ctx.arc(item.x,item.y,2.1,0,Math.PI*2);ctx.fill();
  ctx.fillStyle=target?'#ffe6b4':'#fffffff5';ctx.beginPath();ctx.roundRect(rect.x,rect.y,w,h,5);ctx.fill();
  ctx.strokeStyle=target?'#ce862b':'#77a4b6';ctx.lineWidth=1;ctx.stroke();
  ctx.fillStyle=target?'#783d14':'#173e53';ctx.textAlign='center';ctx.textBaseline='middle';ctx.fillText(name,rect.x+w/2,rect.y+h/2+.3);ctx.textBaseline='alphabetic';
 }
}

function draw3D(){
 drawSky();
 // Quiet distant haze, warm stone, muted grass and water.
 faces=[];groundRect(-3000,-3000,7500,7100,'#a9ceaa',-2);groundRect(0,0,1500,1070,'#cce6b6');groundRect(60,350,570,445,'#b8dbab',.2);groundRect(824,347,430,546,'#c4e3d2',.2);groundRect(50,760,290,260,'#f0e0c6',.2);groundRect(1227,680,229,319,'#f0e0c6',.2);
 groundDisc(515,205,116,75,'#9dc9a4');groundDisc(515,205,110,69,'#64b9d2',.4);groundDisc(515,205,102,62,'#92d8e6',.8);groundDisc(868,192,42,22,'#7bc6d7');
 for(let i=0;i<5;i++)groundDisc(484+i*15,192+Math.sin(simTime*.6+i)*3,11+i%2*4,.7,'rgba(227,240,232,.26)',.9);
 groundRect(133,390,139,147,'#9bc78e',.6);groundRect(147,405,111,117,'#70b77e',.7);
 for(let i=0;i<5;i++)groundRect(147,405+i*23.4,111,11.7,'#82c78b',.75);
 groundRect(147,462,111,1.3,'#e6eadc',.9);groundDisc(910,946,83,55,'#a9d69c');
 // Football pitch markings and botanical garden footpaths.
 groundRect(149,406,1.2,115,'#f5f4e9',.91);groundRect(256,406,1.2,115,'#f5f4e9',.91);
 groundRect(149,406,108,1.2,'#f5f4e9',.91);groundRect(149,520,108,1.2,'#f5f4e9',.91);
 groundDisc(202.5,462,14,14,'#f4f6eb',.92);groundDisc(202.5,462,12.5,12.5,'#82c78b',.93);groundRect(201.8,449,1.2,26,'#f4f6eb',.94);
 road({x:850,y:976},{x:899,y:926},7,'#f5e1b0',.65);road({x:899,y:926},{x:950,y:968},7,'#f5e1b0',.65);
 
 rebuildDecor();blocks.forEach(([x,z,w,d])=>castShadow(x,z,w*.68,d*.7));trees.forEach(([x,z,h])=>{if(Math.hypot(x-eye.x,z-eye.z)<400)groundDisc(x,z,h*.39,h*.32,'#b2d6a0',.3);castShadow(x,z,h*.5,h*.35);});
 const edges=graph.edges();for(const [a,b] of edges)road(graph.vertices[a],graph.vertices[b],22,'#b4c4be',1);
 for(const [a,b] of edges)road(graph.vertices[a],graph.vertices[b],18,'#f4ebda',1.1);
 graph.vertices.forEach(v=>groundDisc(v.x,v.y,9,9,'#f4ebda',1.2));
 // A restrained route ribbon; guidance remains legible without a bright cartoon strip.
 for(let i=1;i<track.length;i++){
  const a=track[i-1],b=track[i],col=b.d<=gaitDistance?'#168c80':'#f2b74f',p={x:a.x,y:a.z},q={x:b.x,y:b.z};
  road(p,q,9,'#fff7df',1.85);road(p,q,6.2,col,2);
  if(a.d<gaitDistance&&b.d>gaitDistance){const t=(gaitDistance-a.d)/(b.d-a.d);road(p,{x:mix(p.x,q.x,t),y:mix(p.y,q.y,t)},6.2,'#168c80',2.08);}
  groundDisc(a.x,a.z,3.1,3.1,a.d<=gaitDistance?'#168c80':'#f2b74f',2.1);
 }
 if(walkPath.length){const v=graph.vertices[walkPath[0]];groundDisc(v.x,v.y,12,12,'#197d78',2.22);groundDisc(v.x,v.y,8.4,8.4,'#d6f2e5',2.25);}
 if(walkPath.length){const v=graph.vertices[walkPath.at(-1)];groundDisc(v.x,v.y,12,12,'#a67559',2.2);groundDisc(v.x,v.y,8.5,8.5,'#f4e6c9',2.3);box(v.x,v.y,1.8,1.8,20,'#68756a');box(v.x,v.y,10,2.8,6,'#987658',20);}
 // Avoid overdraw: distant trees use the same soft palette with simplified canopy.
 blocks.forEach(drawBuilding);trees.forEach(t=>drawTree(...t));
 for(const [x,z,r] of shrubs){if(visibleSphere(x,r,z,r)&&Math.hypot(x-eye.x,z-eye.z)<320){rounded(V(x,r*.48,z),r,r*.6,r*.8,'#84bb78',0,8,4);}}
 benches.forEach(b=>drawBench(...b));
 // Signature gate with teal crossbar and warm flowerbeds.
 box(744,73,6,8,42,'#f4dfbc');box(788,73,6,8,42,'#f4dfbc');box(766,73,51,7,5,'#529e91',42);
 for(const [x,z,r] of shrubs.filter((_,i)=>i%4===0)){if(visibleSphere(x,2,z,r+4)&&Math.hypot(x-eye.x,z-eye.z)<240){
  for(let j=0;j<4;j++){const t=j*Math.PI/2+x;rounded(V(x+Math.cos(t)*r*.65,2.6,z+Math.sin(t)*r*.65),1.35,1.3,1.35,['#f0b0c8','#f0ce6b','#b0a4e5','#f2b985'][j],0,7,4);}
 }}
 drawAvatar();
 faces.sort((a,b)=>b.depth-a.depth).forEach(drawFace);drawLocationLabels();
 if(isOverview($('camera').value)&&walkPath.length){const p=camPoint(V(walkPos.x,38,walkPos.z));if(p.z>3){const q=project(p);ctx.font='600 11px system-ui';const text=avatarNames[avatar],ww=ctx.measureText(text).width+16;ctx.fillStyle='#304a3de8';ctx.beginPath();ctx.roundRect(q.x-ww/2,q.y-19,ww,20,8);ctx.fill();ctx.fillStyle='white';ctx.textAlign='center';ctx.fillText(text,q.x,q.y-5);}}
}
function drawMini(){mc.clearRect(0,0,200,143);mc.fillStyle='#dce8c9';mc.fillRect(0,0,200,143);if(mapImg.complete&&mapImg.naturalWidth)mc.drawImage(mapImg,0,0,200,143);const sx=200/1500,sy=143/1070;if(walkPath.length){mc.beginPath();walkPath.forEach((i,j)=>{const v=graph.vertices[i];j?mc.lineTo(v.x*sx,v.y*sy):mc.moveTo(v.x*sx,v.y*sy);});mc.strokeStyle='#2469dc';mc.lineWidth=2.5;mc.stroke();mc.beginPath();mc.arc(walkPos.x*sx,walkPos.z*sy,4,0,Math.PI*2);mc.fillStyle='#ec916b';mc.fill();mc.strokeStyle='white';mc.lineWidth=1;mc.stroke();}}
function renderScene(){if(currentPage!=='walk')return;const rect=cvs.getBoundingClientRect();if(rect.width<1||rect.height<1)return;const ratio=Math.min(2.25,Math.max(1.25,window.devicePixelRatio||1));W=Math.round(rect.width);H=Math.round(rect.height);if(cvs.width!==Math.round(W*ratio)||cvs.height!==Math.round(H*ratio)){cvs.width=Math.round(W*ratio);cvs.height=Math.round(H*ratio);}ctx.setTransform(ratio,0,0,ratio,0,0);camera();draw3D();if($('showMini').checked)drawMini();}
function loop(now){
 const dt=Math.min(.1,(now-walkLast)/1000||0);walkLast=now;
 if(currentPage==='walk'){
  simTime+=dt;const speed=+$('speed').value;
  if(walking){
   elapsed=Math.min(totalSeconds,elapsed+dt*speed);updateWalkPosition(dt);
   if(elapsed>=totalSeconds){walking=false;walkDone=true;$('pause').disabled=true;updateWalkPosition(dt);}
   $('pause').textContent=walking?'Pause':walkDone?'Pause':'Resume';
  }else walkVelocity=0;
  const target=walking?clamp(walkVelocity/(22*speed),0,1):0;
  gaitBlend=mix(gaitBlend,target,1-Math.exp(-dt*9));
  // Idle breathing and ease-out, plus camera settling after pause.
  if(now-poseLast>28&&(walking||gaitBlend>.015||now-poseLast>95)){poseLast=now;renderScene();}
 }
 requestAnimationFrame(loop);
}
window.addEventListener('resize',renderScene);rebuildDecor();setupWalk();$('buildingSearch').oninput=renderDirectory;renderDirectory();setCamera($('camera').value);requestAnimationFrame(loop);renderScene();
