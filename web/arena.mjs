// Procedural, source-map-faithful Crossbase competition arena.
// The caller owns the camera, player/visibility models and simulation. No scene mutations outside result.
export const CROSSBASE_FLOOR_HEIGHT = 3.2;
export const DEFAULT_ARENA_PALETTE = Object.freeze({
  deck:0x182d40, slab:0x101e30, floor:0x23394a, floorAlt:0x283f51,
  seam:0x344c5e, wall:0x253b50, wallTop:0x476074, frame:0x5e778b,
  rail:0x547084, vent:0x122437, teal:0x4adbc3, amber:0xffb96c, neutral:0xb0d0dc,
});

const hash=(x,y,l)=>((x*73856093)^(y*19349663)^(l*83492791))>>>0;
const teamKey=v=>String(v??'').toLowerCase().match(/^(1|amber|orange|red|b|right|주황|레드)$/)?'amber':'teal';

function normalise(input) {
  if(!Array.isArray(input?.floors)||input.floors.length!==2) throw new TypeError('Crossbase requires exactly two grid floors');
  const {width:w,height:h}=input;
  if(!Number.isInteger(w)||!Number.isInteger(h)||w<2||h<2) throw new TypeError('Invalid map dimensions');
  const grids=input.floors.map((raw,f)=>{
    if(!Array.isArray(raw)||raw.length!==h||raw.some(r=>typeof r!=='string'||r.length!==w||/[^.#]/.test(r))) throw new TypeError('Invalid grid floor '+f);
    return raw;
  });
  return {w,h,grids};
}

/**
 * Floors are separate Groups with y roots 0 and 3.2. Use setFloorView('both'|0|1)
 * for real cutaways. The upper geometry is translucent only in combined view.
 * Coordinates are map-index based, not truthy-string based; wall/open never inferred from decoration.
 */
export function buildArena(THREE,map,options={}) {
  const {w,h,grids}=normalise(map);
  const palette={...DEFAULT_ARENA_PALETTE,...options.palette};
  const root=new THREE.Group(); root.name='Crossbase arena model';
  const floors=[];
  const mats={}, ghosts={}, geometries=new Set(), upperMeshes=[];
  const structural = new Set(['wall','wallTop','frame','rail','tealGlow','amberGlow','neutralGlow','ductLight','vent']);
  // Markings stay stronger than broad horizontal faces so 2F is readable without covering 1F.
  const opacityFor=k=>k==='wallTop'?.58:k.endsWith('Glow')?.62:structural.has(k)?.33:k==='deck'||k==='slab'?.12:.19;
  const registerUpper=(mesh,key)=>{
    if(!ghosts[key]){
      const ghost=mesh.material.clone();
      ghost.transparent=true;ghost.opacity=opacityFor(key);ghost.depthWrite=false;
      ghost.color.lerp(new THREE.Color(0x7fd9ee),structural.has(key)?.36:.20);
      ghosts[key]=ghost;
    }
    upperMeshes.push({mesh,solid:mesh.material,ghost:ghosts[key],key,order:mesh.renderOrder});
  };
  const mat=(k,col,opts={})=>{
    if(!mats[k]) mats[k]=new THREE.MeshStandardMaterial({color:col,roughness:.79,metalness:.19,...opts});
    return mats[k];
  };
  for(const key of Object.keys(palette)) mat(key,palette[key]);
  mat('tealGlow',palette.teal,{emissive:palette.teal,emissiveIntensity:.44,metalness:.06});
  mat('amberGlow',palette.amber,{emissive:palette.amber,emissiveIntensity:.42,metalness:.06});
  mat('neutralGlow',palette.neutral,{emissive:palette.neutral,emissiveIntensity:.2,metalness:.06});
  mat('bluePaint',0x2d6569,{metalness:0});
  mat('amberPaint',0x715639,{metalness:0});
  mat('servicePaint',0x3b5366,{metalness:0});
  mat('upperPaint',0x34545d,{metalness:0});
  mat('ductLight',0x7896a4);
  const cube=new THREE.BoxGeometry(1,1,1); geometries.add(cube);
  const X=x=>x-(w-1)/2, Z=y=>y-(h-1)/2;
  const toWorld=(x,y,floor=0,lift=0)=>new THREE.Vector3(X(x),floor*CROSSBASE_FLOOR_HEIGHT+lift,Z(y));
  const inMap=(x,y)=>Number.isInteger(x)&&Number.isInteger(y)&&x>=0&&x<w&&y>=0&&y<h;
  const stairs=(map.stairs??[]).filter(s=>inMap(s.x,s.y));
  const cams=(map.cameras??[]).filter(c=>inMap(c.x,c.y)&&(c.floor===0||c.floor===1));
  const stairsKeys=new Set(stairs.map(s=>s.x+','+s.y));
  const open=(f,x,y)=>inMap(x,y)&&grids[f][y][x]==='.';
  const bridges=new THREE.Group();bridges.name='Interdeck · Staircases';root.add(bridges);
  mat('stairTread',0x547787);
  mat('stairNose',0xb9edf4,{emissive:0x59aabc,emissiveIntensity:.29,metalness:.24});
  const validStairs=stairs.filter(s=>open(0,s.x,s.y)&&open(1,s.x,s.y));
  for(const s of validStairs){
    const shaft=new THREE.Group();shaft.name=`Stair connector ${s.x},${s.y}`;
    shaft.position.set(X(s.x),0,Z(s.y));bridges.add(shaft);
    // Both maps use the same single cell for the staircase. A compact spiral
    // depicts its real 3.2-unit climb without inventing adjacent walkable tiles.
    const turns=16, rise=CROSSBASE_FLOOR_HEIGHT/turns;
    const exits=(s.direction==='R'?[[1,0],[-1,0],[0,1],[0,-1]]:[[-1,0],[1,0],[0,-1],[0,1]]);
    const [dx,dz]=exits.find(([x,z])=>open(1,s.x+x,s.y+z))??[0,1];
    const exit=Math.atan2(dz,dx), hand=s.direction==='R'?-1:1;
    const aAt=i=>exit+hand*(i-turns+1)*Math.PI/5;
    const make=(name,m,x,y,z,sx,sy,sz,angle=0)=>{
      const o=new THREE.Mesh(cube,mats[m]);o.name=name;o.position.set(x,y,z);o.scale.set(sx,sy,sz);o.rotation.y=-angle;shaft.add(o);return o;
    };
    const treadGeometry=new THREE.CylinderGeometry(1,1,1,10);geometries.add(treadGeometry);
    const spine=new THREE.Mesh(treadGeometry,mats.frame);
    spine.name='Stair spine';spine.position.y=CROSSBASE_FLOOR_HEIGHT*.5;spine.scale.set(.055,CROSSBASE_FLOOR_HEIGHT,.055);shaft.add(spine);
    for(let i=0;i<turns;i++){
      const a=aAt(i), c=Math.cos(a), q=Math.sin(a), y=(i+1)*rise-.033;
      make('Stair tread','stairTread',.235*c,y,.235*q,.38,.066,.235,a);
      make('Stair nosing','stairNose',.417*c,y+.009,.417*q,.037,.067,.235,a);
      const outer=.455;
      make('Stair baluster','rail',outer*c,y+.18,outer*q,.025,.34,.025);
      if(i<turns-1){
        const b=aAt(i+1), u=new THREE.Vector3(outer*c,y+.35,outer*q), v=new THREE.Vector3(outer*Math.cos(b),y+rise+.35,outer*Math.sin(b));
        const d=new THREE.Vector3().subVectors(v,u), m=new THREE.Mesh(cube,mats.stairNose);
        m.name='Stair handrail';m.position.copy(u).lerp(v,.5);m.scale.set(.035,d.length(),.035);m.quaternion.setFromUnitVectors(new THREE.Vector3(0,1,0),d.normalize());shaft.add(m);
      }
    }
  }
  const upperOpenings=new Set(validStairs.map(s=>s.x+','+s.y));
  let markerCount=0;

  function addDisc(group,x,z,size,material,height=.01,segments=20){
    const g=new THREE.CylinderGeometry(size,size,height,segments); geometries.add(g);
    const o=new THREE.Mesh(g,mats[material]);o.position.set(x,.015,z);group.add(o); if(group.parent?.userData.floor===1)registerUpper(o,material);return o;
  }

  for(let f=0;f<2;f++){
    const group = new THREE.Group();group.name=f?'02 · 상층 데크':'01 · 하층 설비';group.position.y=f*CROSSBASE_FLOOR_HEIGHT;
    group.userData.floor=f;
    root.add(group);floors.push(group);
    const scenery=new THREE.Group();scenery.name='Architecture';
    const overlays=new THREE.Group();overlays.name='Surface markings';
    group.add(scenery,overlays);
    const bins={};
    const B=(m,x,y,z,sx,sy,sz,ry=0)=>{
      (bins[m]??=[]).push([x,y,z,sx,sy,sz,ry]);
    };
    const box=(m,x,y,z,sx,sy,sz,ry=0)=>B(m,X(x),y,Z(z),sx,sy,sz,ry);
    function zone(x,y){
      const left=x/(w-1)<.29, right=x/(w-1)>.71, upper=y/(h-1)<.27, lower=y/(h-1)>.73;
      if(left&&(upper||lower))return 'bluePaint';
      if(right&&(upper||lower))return 'amberPaint';
      if(upper||lower)return 'servicePaint';
      return f?'upperPaint':'floor';
    }
    // All tile geometry is sourced from the given grid. Wall height is deliberately cutaway-low
    // for tournament readability rather than presenting full-height walls that obscure actors.
    const wallsH=f?.63:.76;
    for(let y=0;y<h;y++){
      const tileKind=x=>f===1&&upperOpenings.has(x+','+y)?'stair-opening':grids[f][y][x];
      let start=0, type=tileKind(0);
      for(let x=1;x<=w;x++){
        if(x<w&&tileKind(x)===type)continue;
        const length=x-start,cx=(x+start-1)/2;
        if(type!=='stair-opening')box('deck',cx,-.18,y,length,.31,.998);
        if(type==='#'){
          box('wall',cx,wallsH/2-.03,y,length-.016,wallsH,.984);
          box('wallTop',cx,wallsH-.021,y,length-.017,.034,.972);
        }
        start=x;if(x<w)type=tileKind(x);
      }
      for(let x=0;x<w;x++){
        const key=x+','+y, val=hash(x,y,f), isOpen=open(f,x,y);
        if(isOpen){
          if(f===1&&upperOpenings.has(key))continue; // real cutout above the stair treads
          let paint=zone(x,y);
          if(paint==='floor' && val%4===0)paint='floorAlt';
          box(paint,x,-.012,y,.974,.024,.974);
          // Walkway dash / offset markers visually differentiate zones, never physics obstacles.
          if(x%4===1&&open(f,x-1,y)&&open(f,x+1,y)&&!(open(f,x,y-1)&&open(f,x,y+1))){
            box('seam',x,.002,y,.35,.016,.044);
          } else if(y%4===1&&open(f,x,y-1)&&open(f,x,y+1)&&!(open(f,x-1,y)&&open(f,x+1,y))){
            box('seam',x,.002,y,.044,.016,.35);
          }
          if(stairsKeys.has(key)) continue;
          for(const [dx,dz] of [[-1,0],[1,0],[0,-1],[0,1]]){
            const nx=x+dx,ny=y+dz;
            if(open(f,nx,ny))continue;
            const wx=x+dx*.477,wz=y+dz*.477, perp=dz!==0;
            box('seam',wx,.008,wz,perp?.975:.044,.021,perp?.044:.975);
            if(!inMap(nx,ny)&&f>0){
              box('rail',x+dx*.495,.23,y+dz*.495,perp?.995:.045,.043,perp?.045:.995);
              if((x+y)%2===0)box('frame',x+dx*.49,.12,y+dz*.49,.05,.25,.05);
            }
          }
          continue;
        }
        const adj=[[-1,0],[1,0],[0,-1],[0,1]].filter(([dx,dz])=>open(f,x+dx,y+dz));
        if(!adj.length)continue;
        // Detail is inside the blocker cell, inset from its edge. Never changes clearance.
        for(const [dx,dz] of adj){
          const isX=dx!==0, ax=x+dx*.48, az=y+dz*.48;
          box('frame',ax,wallsH-.089,az,isX?.025:.91,.045,isX?.91:.025);
          if(val%7===1){
            box('vent',ax,wallsH*.46,az,isX?.028:.58,.32,isX?.58:.028);
            for(let j=-2;j<=2;j++)
              box('ductLight',ax+dx*.012,wallsH*.46+j*.049,az+dz*.012,isX?.017:.49,.016,isX?.49:.017);
          } else if(val%7===4 || val%7===5){
            const curtainCol=x<w/2?'bluePaint':'amberPaint';
            for(let j=-3;j<=3;j++){
              const a=j*.099;
              box(curtainCol,ax+(isX?0:a),wallsH*.40,az+(isX?a:0),isX?.026:.067,.45-2*Math.abs(j)*.015,isX?.067:.026);
            }
          } else if(val%11===0) {
            box(x<w/2?'tealGlow':'amberGlow',ax,wallsH*.67,az,isX?.025:.29,.039,isX?.29:.025);
          }
        }
        if(adj.length>=2&&val%3===0)box('frame',x,wallsH+.002,y,.84,.05,.84);
        else if(val%10===0){
          box('vent',x,wallsH+.002,y,.67,.036,.67);
          for(let j=-2;j<=2;j++)box('ductLight',x,wallsH+.025,y+j*.113,.49,.022,.044);
        }
      }
    }
    // Beams and fascia live below the deck and do not collide with the walkable grid.
    for(const d of [-1,1]){
      B('slab',0,-.39,d*(h/2-.05),w,.25,.13);
      B('slab',d*(w/2-.05),-.39,0,.13,.25,h);
      B('rail',0,-.25,d*(h/2-.025),w,.057,.10);
      B('rail',d*(w/2-.025),-.25,0,.10,.057,h);
    }
    for(let x=1;x<w-1;x+=4){
      for(const y of [0,h-1]){
        const z=Z(y)+(y===0?-.49:.49);
        B('frame',X(x),-.35,z,.33,.14,.045);
        B(x<w/2?'tealGlow':'amberGlow',X(x),-.35,z*1.001,.18,.039,.042);
      }
    }
    // Hanging structural piers only on actual solid-on-both-floor cells.
    if(f===0)for(let y=1;y<h-1;y++)for(let x=1;x<w-1;x++){
      if(grids[0][y][x]==='#'&&grids[1][y][x]==='#'&&hash(x,y,0)%41===0)
        box('frame',x,1.64,y,.27,2.69,.27);
    }

    for(const s of stairs){
      if(!open(f,s.x,s.y))continue;
      const x=s.x,y=s.y,m='neutralGlow', horizontal=!!(open(f,x-1,y)&&open(f,x+1,y));
      const sx=horizontal?1:0,sz=horizontal?0:1;
      if(f===1&&upperOpenings.has(x+','+y)){
        for(const k of [-1,1]){
          box(m,x+k*.469,.027,y,.061,.041,.95);
          box(m,x,.027,y+k*.469,.95,.041,.061);
        }
      }else{
        box('vent',x,.011,y,.90,.022,.9);
        for(let i=-3;i<=3;i++){
          box('frame',x+i*.1*sx,.023+(.001*(i+3)),y+i*.1*sz,horizontal?.06:.61,.019,horizontal?.61:.06);
        }
        for(const k of [-1,1]){
          box(m,x+k*.415*sz,.026,y+k*.415*sx,horizontal?.82:.039,.024,horizontal?.039:.82);
        }
      }
    }
    for(const c of cams){
      if(c.floor!==f)continue;
      const x=c.x,y=c.y,k=teamKey(c.team), mk=k+'Glow';
      const mark=addDisc(overlays,X(x),Z(y),.34,mk,.014,12);
      mark.name=`Camera ${String(c.team??'')} · ${x},${y}`;mark.userData={kind:'camera',x,y,floor:f,team:c.team};markerCount++;
      const dot=addDisc(overlays,X(x),Z(y),.26,'vent',.025,12);
      dot.position.y=.023;
      box(mk,x,.044,y,.20,.025,.10);
      box(mk,x,.044,y-.11,.077,.025,.105);
      for(const edge of [-1,1])box(mk,x+edge*.385,.036,y,.093,.015,.041);
    }
    for(const [m,transforms] of Object.entries(bins)){
      const inst=new THREE.InstancedMesh(cube,mats[m],transforms.length);
      inst.name=m;inst.userData.floor=f;
      const t=new THREE.Object3D();
      transforms.forEach(([x,y,z,a,b,c,ry],i)=>{
        t.position.set(x,y,z);t.scale.set(a,b,c);t.rotation.set(0,ry,0);t.updateMatrix();inst.setMatrixAt(i,t.matrix);
      });
      inst.instanceMatrix.needsUpdate=true;
      if(typeof inst.computeBoundingSphere==='function')inst.computeBoundingSphere();
      inst.castShadow=options.shadows===true;
      inst.receiveShadow=options.shadows===true;
      scenery.add(inst);
      if(f===1)registerUpper(inst,m);
    }
  }
  let bothMode;
  const setFloorView=(view='both')=>{
    const both=view==='both'||view==='all'||view==null;
    if(!both&&![0,1,'0','1'].includes(view))return false;
    floors.forEach((g,i)=>g.visible=both||i===Number(view));
    bridges.visible=both;
    if(both!==bothMode){
      for(const {mesh,solid,ghost,key,order} of upperMeshes){
        mesh.material=both?ghost:solid;
        // Both modes share the same scene; do not leak ghosting into CCTV/FP.
        mesh.renderOrder=both?(structural.has(key)?12:10):order;
      }
      bothMode=both;
    }
    return true;
  };
  setFloorView('both');
  const dispose=()=>{for(const g of geometries)g.dispose();for(const m of [...Object.values(mats),...Object.values(ghosts)])m.dispose();};
  return {root,group:root,floors,bridges,toWorld,setFloorView,dispose,markerCount,dimensions:{width:w,height:h,floorHeight:CROSSBASE_FLOOR_HEIGHT}};
}
