'use strict';
const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const vm=require('node:vm');
const root=path.resolve(__dirname,'..');
const panel={classList:{contains:()=>false,add(){},remove(){}}};
const canvas={getContext:()=>({}),getBoundingClientRect:()=>({width:0,height:0}),closest:()=>panel};
const nodes={
 scene:canvas,miniMap:{getContext:()=>({})},camera:{value:'follow',selectedOptions:[{text:'Third person'}]},
 showLabels:{checked:true},showMini:{checked:true},buildingSearch:{value:''},speed:{value:'1'}
};
const $=id=>nodes[id]??(nodes[id]={value:'0',style:{},replaceChildren(){},append(){},selectedOptions:[{text:'Test'}]});
const sandbox={console,Image:class{},performance,document:{querySelectorAll:()=>[],addEventListener(){}},
 window:{addEventListener(){}},requestAnimationFrame(){},$,el:()=>({}),options(){},currentPage:'walk'};
vm.createContext(sandbox);
const read=n=>fs.readFileSync(path.join(root,n),'utf8');
vm.runInContext(read('data.js')+'\n'+read('algorithms.js')+'\nconst graph=new Graph(CAMPUS);',sandbox);
vm.runInContext(read('scene.js'),sandbox);
const result=vm.runInContext(`
 W=1200;H=800;
 if(buildingNames.length!==32||new Set(buildingNames).size!==32||allLocations().length!==36)throw Error('Building directory mismatch');
 if(new Set(modes).size!==12)throw Error('Camera preset mismatch');
 const eyes=[];
 for(const mode of modes){setCamera(mode);camera();if(!Number.isFinite(eye.x+eye.y+eye.z+focal))throw Error('Invalid camera '+mode);eyes.push([mode,eye.x,eye.y,eye.z,forward.x,forward.z]);}
 if(new Set(eyes.map(e=>e.slice(1).map(n=>n.toFixed(2)).join(','))).size!==12)throw Error('Duplicate camera view');
 setCamera('top');camera();
 for(const x of [0,1500])for(const z of [0,1070]){const p=project(camPoint(V(x,0,z)));if(p.x<0||p.y<0||p.x>W||p.y>H)throw Error('Top view clipping');}
 setCamera('aerial');camera();
 for(const x of [0,1500])for(const z of [0,1070]){const p=project(camPoint(V(x,0,z)));if(p.x<0||p.y<0||p.x>W||p.y>H)throw Error('Aerial clipping');}
 let tested=0;
 const dest=graph.vertices.map((v,i)=>v.destination?i:-1).filter(i=>i>=0);
 for(const a of dest)for(const b of dest){
  const routes=graph.yen(a,b,3).routes;
  for(let r=0;r<routes.length;r++){
   setupWalk(a,b,r,routes);
   for(let j=0;j<=20;j++){elapsed=totalSeconds*j/20;updateWalkPosition(.1);if(!Number.isFinite(walkPos.x+walkPos.z+walkHeading))throw Error('Invalid walking position');}
   const v=graph.vertices[b];if(Math.hypot(walkPos.x-v.x,walkPos.z-v.y)>1e-6)throw Error('Incorrect route endpoint');
   tested++;
  }
 }
 ({tested,structures:buildingNames.length,landmarks:otherLandmarks.length,cameras:modes.length})
`,sandbox);
assert.equal(result.tested,936);
console.log('PASS:',result.cameras,'camera modes,',result.structures,'buildings,',result.landmarks,'landmarks,',result.tested,'route endpoint checks');
