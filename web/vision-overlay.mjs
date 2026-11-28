/** Map only the server-authoritative vision. Set membership avoids counting overlapping sensors twice. */
const key=p=>p.join(",");
export const visionOverlayEnabled=(on,layout,teamFilter)=>on&&layout==="overview"&&teamFilter==="all";
export function classifyVision(vision){
 const union=new Map();
 for(let team=0;team<2;team++){
   for(const p of vision[team]){
     const id=key(p),prev=union.get(id);
     if(prev)prev.mask|=1<<team;else union.set(id,{p,mask:1<<team});
   }
 }
 const cells=Array.from({length:2},()=>[[],[],[]]);
 for(const {p,mask} of union.values())cells[p[0]][mask-1].push(p);
 return cells;
}
export function createVisionOverlay(T,scene,world,capacity){
 const root=new T.Group();root.name="Team visibility overlay";root.visible=false;scene.add(root);
 const geo=new T.PlaneGeometry(.94,.94).rotateX(-Math.PI/2);
 const palette=[["#36e4dd","#b0fffa"],["#ffb34f","#ffdda3"],["#c18bff","#ecd9ff"]];
 const textures=palette.map(([base,line],index)=>{
   const tile=document.createElement("canvas");tile.width=48;tile.height=48;
   const c=tile.getContext("2d");c.globalAlpha=.55;c.fillStyle=base;c.fillRect(0,0,48,48);
   c.globalAlpha=.95;c.strokeStyle=line;c.lineWidth=2.4;c.beginPath();
   if(index!==1)for(let k=-48;k<=48;k+=12){c.moveTo(k,48);c.lineTo(k+48,0);}
   if(index!==0)for(let k=-48;k<=48;k+=12){c.moveTo(k,0);c.lineTo(k+48,48);}
   c.stroke();
   const tex=new T.CanvasTexture(tile);tex.colorSpace=T.SRGBColorSpace;return tex;
 });
 const layers=Array.from({length:2},(_,floor)=>textures.map((map)=>{
   const mat=new T.MeshBasicMaterial({map,transparent:true,opacity:floor?.43:.58,depthWrite:false,toneMapped:false,polygonOffset:true,polygonOffsetFactor:-1});
   const mesh=new T.InstancedMesh(geo,mat,capacity);mesh.count=0;
   mesh.frustumCulled=false;mesh.renderOrder=3;root.add(mesh);return mesh;
 }));
 const move=new T.Matrix4();let prior=null;
 function paint(vision,floor,on){
   root.visible=!!on;if(!on)return;
   if(vision!==prior){
     const tiles=classifyVision(vision);
     layers.forEach((group,f)=>group.forEach((mesh,c)=>{
       mesh.count=tiles[f][c].length;
       tiles[f][c].forEach((p,n)=>{const q=world(p,.064);mesh.setMatrixAt(n,move.makeTranslation(q.x,q.y,q.z));});
       mesh.instanceMatrix.needsUpdate=true;
     }));
     prior=vision;
   }
   layers.forEach((group,f)=>group.forEach(mesh=>{mesh.visible=floor==="both"||Number(floor)===f;}));
 }
 return {paint};
}
