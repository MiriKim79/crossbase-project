import * as T from './vendor/three.module.js';
import {buildArena} from './arena.mjs';
import {createActor,poseActor} from './actors.mjs';
import {createEffects} from './effects.mjs';
import {createCctvWall,paintCctvWall,wallDrawDue} from './cctv-wall.mjs';
import {createVisionOverlay,visionOverlayEnabled} from './vision-overlay.mjs';
import {effectsAreValid,transitionEffects,effectVisible,keepEffects} from './fx-state.mjs';
import {cropEnabled,homeCrop,editCrop,applyCrop} from './observer-controls.mjs';
const $=id=>document.getElementById(id), el=$('viewport');
const clamp=(v,lo,hi)=>Math.max(lo,Math.min(v,hi));
const team=t=>t===0?'A':'B', role=b=>b.seeker?'술래':'도망자', label=b=>team(b.team)+'팀 '+role(b)+' '+(b.seeker?b.id%5+1:b.id%5-1);
const key=p=>p.join(','), eq=(a,b)=>a&&b&&key(a)===key(b);
const floorName=f=>Number(f)===0?'1층 운송 홀':'2층 관제 데크';
async function req(path,method='GET'){
  const r=await fetch('/api/'+path,{method,cache:'no-store'}); if(!r.ok)throw Error(await r.text());return r.json();
}
let raw, arena, scene, camera, renderer, fx, teamVisionOverlay, tallWalls=[], floors=[], cams=[], stairKeys=new Set(), actorMap=new Map(), objects=new Map(), fog, shadeMatrices, frame, prev, history=[], replay=false, index=0, playing=false, pending=false, stamp=0, timeout=0, drag=null, movement=null, stairsQueued=false, goal=null;
const keys=new Set();
const tmp=new T.Vector3(), center=new T.Vector3(), testMatrix=new T.Matrix4();
let layout='overview', viewYaw=.25, pitch=.99, viewRadius=44, floorChoice='both', vision='all', activePov='seeker', split='teams', playerId=-1;
let activeProfiles={a:'',b:''}, profileNames=new Map(), setupWasPlaying=false;
const makeLook=()=>({yaw:0,pitch:0,seenYaw:0,seenPitch:0,last:null});
const look={seeker:makeLook(),runner:makeLook()};
const wrapAngle=x=>Math.atan2(Math.sin(x),Math.cos(x));
function settleLook(angles,targetYaw,now){
 const targetPitch=angles.pitch;
 if(angles.last===null){
   angles.seenYaw=wrapAngle(targetYaw);angles.seenPitch=targetPitch;
 }else{
   // Per-pane elapsed time, bounded after tab suspension; yaw follows the shortest arc.
   const dt=clamp((now-angles.last)/1000,0,.05);
   const k=-Math.expm1(-dt/.14);
   angles.seenYaw=wrapAngle(angles.seenYaw+clamp(wrapAngle(targetYaw-angles.seenYaw)*k,-3.7*dt,3.7*dt));
   angles.seenPitch+=clamp((targetPitch-angles.seenPitch)*k,-2.8*dt,2.8*dt);
 }
 angles.last=now;
}
const povIds={seeker:'seekerSelect',runner:'runnerSelect'};
const feedIds={cctv:'cameraSelect',...povIds};
function focusedFeed(){
 return layout==='grid'&&split==='cameras'
   ?viewPanes.find(([,id])=>document.activeElement===$(id))?.[0]:undefined;
}
let wallCells=[], wallLast=-Infinity, ptzMode=false;
const crops=new Map();
const hasPtz=()=>cropEnabled(layout,split,vision,playerId);
const activeCrop=c=>crops.get(c)??homeCrop();
function adjustPtz(cmd,x=0,y=0){
 const c=selectedCam();if(!c||!ptzMode||!hasPtz())return;
 crops.set(c,editCrop(activeCrop(c),cmd,x,y));paintPtz();
}
function paintPtz(){
 const available=hasPtz(),active=available&&ptzMode,c=selectedCam();
 $('ptzToggle').hidden=!available;$('ptzToggle').setAttribute('aria-pressed',String(active));
 $('ptzPad').hidden=!active;$('cctvView').toggleAttribute('data-ptz-active',active);
 if(c)$('cctvMeta').textContent=floorName(c.floor)+(active?' · '+activeCrop(c).zoom.toFixed(1)+'× · 먼저 확대, 드래그로 이동':' · 고정 카메라')+' · 우클릭: 전체 CCTV';
}
const teamPanes=[[0,'teamAView'],[1,'teamBView']];
const viewPanes=[['cctv','cctvView'],['seeker','seekerView'],['runner','runnerView']];
const selectedBot=k=>frame?.bots.find(b=>b.id===Number($(povIds[k]).value));
const ray=new T.Raycaster(), pointer=new T.Vector2(), plane=new T.Plane(new T.Vector3(0,1,0),0);
const materials={
  point:new T.MeshStandardMaterial({color:0xffdf80,emissive:0xffbd48,emissiveIntensity:.85,metalness:.5,roughness:.25}),
  pointRing:new T.MeshBasicMaterial({color:0xc4983f}),
  cage:[0x4bf2dc,0xffb76b].map(c=>new T.MeshStandardMaterial({color:c,emissive:c,emissiveIntensity:.22,metalness:.6,roughness:.42})),
  dark:new T.MeshStandardMaterial({color:0x131c2b,metalness:.6,roughness:.46}),
};
const geom={point:new T.OctahedronGeometry(.19,0), ring:new T.TorusGeometry(.24,.028,6,16), bar:new T.BoxGeometry(1,1,1), jailRing:new T.TorusGeometry(.43,.032,6,24)};
const world=(p,lift=0)=>arena.toWorld(p[1],p[2],p[0],lift);
function open(p,gateAccess=false){const tile=raw[p[0]]?.[p[2]]?.[p[1]];return !!tile&&tile!=='#'&&(tile!=='S'||gateAccess);}
function roleGate(seeker,rules){return seeker?rules?.seekerWalls===true:rules?.runnerWalls===true;}
function los(a,b){
 if(a[0]!==b[0]||!open(a)||!open(b))return false;
 const dx=b[1]-a[1],dy=b[2]-a[2],n=Math.max(Math.abs(dx),Math.abs(dy))*12;
 let px=a[1],py=a[2];
 for(let i=1;i<=n;i++){const x=Math.floor(a[1]+.5+dx*i/n),y=Math.floor(a[2]+.5+dy*i/n);if(x!==px&&y!==py&&(!open([a[0],x,py])||!open([a[0],px,y])))return false;if(!open([a[0],x,y]))return false;px=x;py=y;}
 return true;
}
function cameraCan(c,p){if(p[0]!==c.floor)return false;const d=(p[1]-c.x)*(c.team===0?1:-1);return d>=Math.abs(p[2]-c.y)&&los([c.floor,c.x,c.y],p)}
function botCan(b,p){return b&&b.p[0]===p[0]&&Math.hypot(p[1]-b.p[1],p[2]-b.p[2])<=7&&los(b.p,p)}
function init3d(){
  scene=new T.Scene();scene.background=new T.Color(0x09121e);scene.fog=new T.Fog(0x09121e,49,98);
  renderer=new T.WebGLRenderer({antialias:true,powerPreference:'high-performance',preserveDrawingBuffer:false});
  renderer.setPixelRatio(Math.min(devicePixelRatio,1.75));renderer.outputColorSpace=T.SRGBColorSpace;
  renderer.toneMapping=T.ACESFilmicToneMapping;renderer.toneMappingExposure=1.48;
  renderer.domElement.setAttribute('aria-label','교차 기지 3D 경기장');
  el.prepend(renderer.domElement);camera=new T.PerspectiveCamera(44,1,.09,125);
  const hemi=new T.HemisphereLight(0xb6dbff,0x34434e,2.4), sun=new T.DirectionalLight(0xfff0dd,2.6), fill=new T.DirectionalLight(0x79bfd4,1.0);
  sun.position.set(10,22,7);fill.position.set(-12,5,-11);scene.add(hemi,sun,fill);
  const steps=[];
  raw.forEach((rows,f)=>rows.forEach((r,y)=>r.forEach((s,x)=>{
   if((s==='L'||s==='R')&&f===0){steps.push({x,y,direction:s});stairKeys.add(x+','+y)}
   if(s==='>'||s==='<')cams.push({x,y,floor:f,team:s==='>'?0:1});
  })));
  cams.sort((a,b)=>a.floor-b.floor||a.team-b.team||a.y-b.y);
  const counts={};cams.forEach(c=>{const k=c.floor+':'+c.team;c.n=counts[k]=(counts[k]??0)+1;});
  arena=buildArena(T,{width:39,height:27,floors:raw.map(rows=>rows.map(r=>r.map(c=>c==='#'?'#':'.').join(''))),stairs:steps,cameras:cams});
  scene.add(arena.root);fx=createEffects(T,scene,world);
  teamVisionOverlay=createVisionOverlay(T,scene,world,39*27);
  for(let f=0;f<2;f++){
    const g=new T.Group();floors.push(g);scene.add(g);
    const blocked=raw[f].flatMap((row,y)=>row.map((c,x)=>c==='#'?[x,y]:null).filter(Boolean));
    const cap=new T.InstancedMesh(new T.BoxGeometry(.978,2.05,.978),new T.MeshStandardMaterial({color:f?0x284756:0x293f53,metalness:.16,roughness:.82}),blocked.length);
    blocked.forEach(([x,y],i)=>cap.setMatrixAt(i,testMatrix.makeTranslation(x-19,f*3.2+1.69,y-13)));
    cap.instanceMatrix.needsUpdate=true;cap.visible=false;scene.add(cap);tallWalls.push(cap);
    raw[f].forEach((row,y)=>row.forEach((tile,x)=>{if(tile==='S')createGate(f,x,y);}));
  }
  fog=new T.InstancedMesh(new T.PlaneGeometry(.985,.985).rotateX(-Math.PI/2),new T.MeshBasicMaterial({color:0x08131c,transparent:true,opacity:.56,depthWrite:false,polygonOffset:true,polygonOffsetFactor:-1}),39*27*2);
  fog.count=0;fog.frustumCulled=false;fog.renderOrder=2;scene.add(fog);shadeMatrices=[];
  raw.forEach((rows,f)=>rows.forEach((r,y)=>r.forEach((s,x)=>{if(s!=='#'&&s!=='S')shadeMatrices.push([[f,x,y],new T.Matrix4().makeTranslation(x-19,f*3.2+.034,y-13)]);})));
  new ResizeObserver(()=>{
    const w=el.clientWidth,h=el.clientHeight;if(!w||!h)return;renderer.setSize(w,h,false);camera.aspect=w/h;camera.updateProjectionMatrix();
  }).observe(el);
  cams.forEach((c,i)=>$('cameraSelect').append(new Option(floorName(c.floor)+' · '+team(c.team)+' CCTV '+c.n,i)));
  wallCells=createCctvWall(document,$('cctvWall'),cams,(i)=>{
    setLayout('grid');setSplit('cameras');
    $('cameraSelect').value=String(i);$('cameraSelect').onchange();
    $('cctvView').focus({preventScroll:true});
  });
  requestAnimationFrame(draw);
}
function addActor(b){
  const model=createActor(T,team(b.team),b.seeker?'seeker':'runner');
  const ring=new T.Mesh(new T.TorusGeometry(b.seeker?.3:.24,.025,6,18),new T.MeshBasicMaterial({color:b.team===0?0x72f8da:0xffc277,transparent:true,opacity:.87}));
  ring.rotation.x=-Math.PI/2;ring.position.y=.03;model.add(ring);scene.add(model);const data={model,yaw:b.team===0?Math.PI/2:-Math.PI/2};actorMap.set(b.id,data);
  return data;
}
function marker(id,p,type,t=0){
  let m=objects.get(id);
  if(!m){
    m=new T.Group();m.userData={type,p};m.position.copy(world(p));floors[p[0]].add(m);objects.set(id,m);
    if(type==='point'){
      const g=new T.Mesh(geom.point,materials.point);g.position.y=.33;m.add(g);
      const q=new T.Mesh(geom.ring,materials.pointRing);q.position.y=.035;q.rotation.x=-Math.PI/2;m.add(q);
    }else{
      const q=new T.Mesh(geom.jailRing,materials.cage[t]);q.position.y=.07;q.rotation.x=-Math.PI/2;m.add(q);
      for(let i=0;i<4;i++){
        const pole=new T.Mesh(geom.bar,materials.cage[t]);pole.position.set(i&1?.34:-.34,.59,i&2?.34:-.34);pole.scale.set(.043,1.13,.043);m.add(pole);
        const beam=new T.Mesh(geom.bar,materials.cage[t]);beam.position.set(i<2?0:i===2?-.34:.34,1.13,i<2?i===0?-.34:.34:0);beam.scale.set(i<2?.72:.042,.042,i<2?.042:.72);m.add(beam);
      }
    }
  }
  return m;
}
// Static neutral terrain sign; no information about occupying units is encoded in it.
const gates=[];
function createGate(f,x,y){
 const g=new T.Group(), p=[f,x,y];
 g.position.copy(world(p));floors[f].add(g);
 const shell=new T.Mesh(geom.bar,new T.MeshStandardMaterial({color:0x3c3154,transparent:true,roughness:.67}));
 g.add(shell);
 const edge=new T.LineSegments(new T.EdgesGeometry(geom.bar),new T.LineBasicMaterial({color:0xe7bdff,transparent:true,opacity:.95}));
 shell.add(edge);
 const canvas=document.createElement('canvas');canvas.width=256;canvas.height=72;
 const ctx=canvas.getContext('2d');ctx.fillStyle='#251935';ctx.fillRect(0,0,256,72);
 ctx.strokeStyle='#ede0ff';ctx.lineWidth=5;ctx.strokeRect(2,2,252,68);
 ctx.fillStyle='#fff4da';ctx.font='bold 33px system-ui,sans-serif';ctx.textAlign='center';ctx.textBaseline='middle';
 ctx.fillText('⇄ 술래 전용',128,36);
 const texture=new T.CanvasTexture(canvas);texture.colorSpace=T.SRGBColorSpace;
 const sign=new T.Sprite(new T.SpriteMaterial({map:texture,depthWrite:false,toneMapped:false,transparent:true}));
 sign.scale.set(1.58,.44,1);g.add(sign);gates.push({g,p,shell,edge,sign,ctx,texture,label:null});
}
function paintGates(f,b,c){
 const runnerGate=frame.rules?.runnerWalls===true;
 const gateRules=runnerGate||frame.rules?.seekerWalls===true;
 const label=runnerGate?'⇄ 도망자 전용':'⇄ 술래 전용';
 for(const gate of gates){
   const {g,p,shell,edge,sign,ctx,texture}=gate;
   if(gate.label!==label){
     ctx.fillStyle='#251935';ctx.fillRect(6,6,244,60);
     ctx.fillStyle='#fff4da';ctx.fillText(label,128,36);texture.needsUpdate=true;gate.label=label;
   }
   g.visible=(f==='both'||Number(f)===p[0])&&!(b&&eq(b.p,p));
   if(!g.visible)continue;
   const height=b||c?2.05:.75,ghost=f==='both'&&p[0]===1;
   shell.position.y=.64+height/2;shell.scale.set(.94,height,.94);
   shell.material.opacity=ghost?.37:1;shell.material.depthWrite=!ghost;
   shell.material.color.setHex(gateRules?0x3c3154:0x253b50);
   edge.visible=sign.visible=gateRules;sign.position.y=b||c?1.7:1.48;
 }
}

function selectedCam(){return cams[Number($('cameraSelect').value)]}
function paintVisibility(f,b,c,teamFilter){
 const v=!b&&!c&&teamFilter!=='all'?new Set(frame.vision[Number(teamFilter)].map(key)):null;
 const active=p=>f==='both'||Number(f)===p[0];arena.setFloorView(f);
 floors.forEach((g,i)=>g.visible=f==='both'||Number(f)===i);
 tallWalls.forEach((g,i)=>g.visible=!!(b||c)&&Number(f)===i);
 for(const x of frame.bots){
   const d=actorMap.get(x.id);
   if(d)d.model.visible=active(x.p)&&(!b||b.id!==x.id&&botCan(b,x.p))&&(!c||cameraCan(c,x.p))&&(!v||x.team===Number(teamFilter)||v.has(key(x.p)));
 }
 for(const [id,m] of objects){
   const p=m.userData.p;
   m.visible=m.userData.type==='prison'||((!v||v.has(key(p)))&&(!c||cameraCan(c,p))&&(!b||botCan(b,p)));
 }
 fog.count=0;
 if(v)for(const [p,m] of shadeMatrices)if(active(p)&&!v.has(key(p)))fog.setMatrixAt(fog.count++,m);
 fog.instanceMatrix.needsUpdate=true;
}
function draw(now){
 requestAnimationFrame(draw);if(!frame)return;
 const blend=replay||!prev?1:clamp((now-stamp+24)/(485/Number($('speed').value)),0,1);
 for(const b of frame.bots){
   const data=actorMap.get(b.id),old=prev?.bots.find(x=>x.id===b.id),to=world(b.p);
   if(!data)continue;
   const moving=!!old&&!old.jailed&&!b.jailed&&!eq(old.p,b.p);
   if(moving){
     const dx=b.p[1]-old.p[1],dz=b.p[2]-old.p[2];
     if(dx||dz)data.yaw=Math.atan2(dx,dz);
     if(old.p[0]===b.p[0])to.lerpVectors(world(old.p),to,blend);
   }
   if(b.jailed){
     const ang=(b.id%5)*2.1;to.x+=Math.cos(ang)*.17;to.z+=Math.sin(ang)*.17;
   }
   data.model.position.copy(to);data.model.rotation.y=data.yaw;
   poseActor(data.model,now*Number($('speed').value)/90,moving&&blend<.99,b.jailed);
 }
 for(const m of objects.values())if(m.visible&&m.userData.type==='point'){
   m.children[0].rotation.y=now/460;m.children[0].position.y=.35+Math.sin(now/350+m.position.x)*.07;
 }
 drawLayout(now);
}
function renderView(w,h,b=null,c=null,angles=null,teamFilter=vision,now=0){
 const f=b?String(b.p[0]):c?String(c.floor):floorChoice;
 paintVisibility(f,b,c,teamFilter);
 teamVisionOverlay.paint(frame.vision,f,visionOverlayEnabled($('teamVisionToggle').checked,layout,teamFilter));paintGates(f,b,c);
 const local=p=>b?botCan(b,p):cameraCan(c,p);
 const scope=(b||c)?{sensor:local,originSensor:b?(p,s)=>botCan(s.bots.find(q=>q.id===b.id),p):local}:teamFilter==='all'?{}:{
   team:Number(teamFilter),vision:new Set(frame.vision[Number(teamFilter)].map(key))};
 fx.paint(now,f,scope);
 camera.aspect=w/h;
 camera.fov=c?72:b?69:44;
 applyCrop(camera,w,h,c&&ptzMode&&hasPtz()?activeCrop(c):null);
 if(c){
   camera.position.copy(world([c.floor,c.x,c.y],2.42));camera.position.x-=c.team===0?.08:-.08;
   tmp.copy(camera.position).add(new T.Vector3(c.team===0?6:-6,-1.14,0));camera.lookAt(tmp);scene.fog.near=26;scene.fog.far=90;
 }else if(b){
   const d=actorMap.get(b.id);camera.position.copy(d.model.position);camera.position.y+=b.jailed?.87:1.07;
   settleLook(angles,d.yaw+angles.yaw,now);
   const a=angles.seenYaw,p=angles.seenPitch,cp=Math.cos(p);
   tmp.copy(camera.position).add(new T.Vector3(Math.sin(a)*cp,Math.sin(p),Math.cos(a)*cp));camera.lookAt(tmp);
   scene.fog.near=5.8;scene.fog.far=20;
 }else{
   const chosen=floorChoice==='both'?1.0:Number(floorChoice)*3.2;
   center.set(0,chosen,0);
   const r=viewRadius*Math.max(1,.98/camera.aspect);
   camera.position.set(Math.sin(viewYaw)*Math.cos(pitch)*r,chosen+Math.sin(pitch)*r,Math.cos(viewYaw)*Math.cos(pitch)*r);
   camera.lookAt(center);scene.fog.near=Math.max(40,r+7);scene.fog.far=r+80;
 }
 camera.updateProjectionMatrix();renderer.render(scene,camera);
}
function drawLayout(now){
 const w=el.clientWidth,h=el.clientHeight;
 if(!w||!h)return;
 if(layout==='cctvAll'&&!wallDrawDue(wallLast,now))return;
 renderer.setScissorTest(false);renderer.setViewport(0,0,w,h);
 if(layout==='cctvAll'){
   wallLast=now;paintCctvWall(renderer,el.getBoundingClientRect(),wallCells,(pw,ph,c)=>renderView(pw,ph,null,c,null,vision,now));return;
 }
 if(layout==='overview'){renderView(w,h,null,null,null,vision,now);return;}
 // One WebGL context and one simulation tick; only the viewing angle differs.
 renderer.clear();
 const host=el.getBoundingClientRect();renderer.setScissorTest(true);
 try{
  const teams=split==='teams';
  for(const [kind,id] of (teams?teamPanes:viewPanes)){
    const r=$(id).getBoundingClientRect(),pw=Math.round(r.width),ph=Math.round(r.height);
    if(pw<1||ph<1)continue;
    const x=Math.round(r.left-host.left),y=Math.round(host.bottom-r.bottom);
    renderer.setViewport(x,y,pw,ph);renderer.setScissor(x,y,pw,ph);
    if(teams){renderView(pw,ph,null,null,null,kind,now);continue;}
    const b=kind==='cctv'?null:selectedBot(kind),c=kind==='cctv'?selectedCam():null;
    if(b||c)renderView(pw,ph,b,c,look[kind],vision,now);
  }
 }finally{renderer.setScissorTest(false);}
}
function eventsFor(current,previous){
 const filtered=vision!=='all', scope=filtered
   ?{team:Number(vision),vision:new Set(current.vision[Number(vision)].map(key))}:{};
 const changes=[];
 if(current.effects){
   for(const event of current.effects){
     if(!effectVisible(event.p,floorChoice,scope)||event.type==='jail')continue;
     const b=current.bots.find(q=>q.id===event.bot), n=event.points, score=n?' +'+n:'';
     if(event.type==='point')changes.push(team(event.team)+'팀 포인트 +1');
     if(event.type==='capture')changes.push((b?label(b):'도망자')+' 포획 · '+team(event.team)+'팀'+score);
     if(event.type==='rescue')changes.push((b?label(b):'도망자')+' 구출'+score);
   }
 }else if(previous&&!filtered){
   current.bots.forEach(b=>{
     const o=previous.bots.find(q=>q.id===b.id);if(!o||!effectVisible(b.p,floorChoice))return;
     if(!o.jailed&&b.jailed)changes.push(label(b)+' 포획됨');
     if(o.jailed&&!b.jailed)changes.push(label(b)+' 구출됨');
   });
 }
 if(current.end&&!previous?.end)changes.push(resultText(current.end));
 return changes.map(x=>'['+fmt(Math.ceil(current.tick/2))+'] '+x);
}
const resultText=s=>({DRAW:'무승부','A WIN':'A팀 승리','B WIN':'B팀 승리'}[s]||'경기 종료');
const fmt=n=>String(Math.floor(n/60)).padStart(2,'0')+':'+String(n%60).padStart(2,'0');
function paintHud(){
 if(!frame)return;
 $('scoreA').textContent=frame.score[0];$('scoreB').textContent=frame.score[1];
 for(let i=0;i<2;i++)$('alive'+team(i)).textContent='도망자 '+frame.bots.filter(b=>b.team===i&&!b.seeker&&!b.jailed).length+' / 3';
 $('time').textContent=fmt(Math.max(0,180-Math.floor(frame.tick/2)));
 $('tick').textContent=frame.tick+' / 360 틱';
 $('phase').textContent=frame.end?'경기 종료':replay?'리플레이':playing?'경기 진행 중':frame.tick?'일시 정지':'경기 준비';
 $('result').hidden=!frame.end;$('result').textContent=frame.end?resultText(frame.end):'';
 $('play').textContent=playing?'❚❚ 일시정지':frame.tick?'▶ 재생':'▶ 시작';
 $('play').disabled=pending||(!replay&&!!frame.end);$('step').disabled=pending||(!replay&&!!frame.end)||(replay&&index>=history.length-1);
 $('botA').disabled=pending||!$('botA').options.length;$('botB').disabled=pending||!$('botB').options.length;$('reset').disabled=pending||!$('botA').options.length;$('open').disabled=pending;$('save').disabled=pending||history.length<2;
 $('scrub').max=String(Math.max(0,history.length-1));$('scrub').value=index;
 const overview=layout==='overview',teams=layout==='grid'&&split==='teams',p=playerId;
 $('floorRow').hidden=!overview&&!teams;$('visionRow').hidden=!overview;
 $('visionOverlayControl').hidden=!overview;
 $('teamVisionToggle').disabled=vision!=='all';
 $('visionOverlayLegend').hidden=!visionOverlayEnabled($('teamVisionToggle').checked,layout,vision);
 $('visionOverlayUnavailable').hidden=!(overview&&vision!=='all');
 $('activeA').textContent=replay?'A팀':(profileNames.get(activeProfiles.a)??'A팀');
 $('activeB').textContent=replay?'B팀':(profileNames.get(activeProfiles.b)??'B팀');
 $('currentSeed').textContent=(replay?'저장된 경기 · ':'')+'시드 '+frame.seed;
 if(teams)paintTeamCards();

 $('touch').hidden=layout==='cctvAll'||replay||p<0||!!frame.end;
 $('hint').textContent=p>=0&&!replay?(floorChoice==='both'?'위치를 클릭해 이동하려면 층을 선택하세요 · WASD · E 계단':'클릭 목적지 · WASD 이동 · E 계단'):'드래그로 회전 · 휠로 확대';
 $('feed').textContent=(floorChoice==='both'?'1·2층 동시 보기 · 2층 반투명':floorName(Number(floorChoice)))+(frame.rules?.runnerWalls?' · ⇄ 도망자 전용 가벽':frame.rules?.seekerWalls?' · ⇄ 술래 전용 가벽':'');
 paintLayoutHint();
 $('setupStart').disabled=pending||!$('botA').value||!$('botB').value;

 paintPtz();
 for(const kind of Object.keys(look)){const b=selectedBot(kind);if(b)$(kind+'Meta').textContent=floorName(b.p[0])+(b.jailed?' · 감금 중':'');}
 const logs=[];if(overview)for(let i=index;i>0&&logs.length<5;i--)logs.push(...eventsFor(history[i],history[i-1]));
 if(!overview)logs.push('사건 효과는 각 관전 화면의 시야 안에서만 표시됩니다.');
 $('events').replaceChildren(...(logs.length?logs:['아직 기록된 사건이 없습니다']).map(x=>{const li=document.createElement('li');li.textContent=x;return li;}));
}
function paintLayoutHint(){
 $('layoutHint').textContent=layout==='overview'?(floorChoice==='both'?'1·2층 전체를 한눈에':floorName(floorChoice)+'만 표시'):
  layout==='cctvAll'?'고정 카메라 '+cams.length+'대 동시 · 선택하면 확대':
  split==='teams'?'팀별 시야 · 현재 '+frame.tick+'틱':
  focusedFeed()?'A/D · ←/→ 시점 전환 · Esc 선택 해제':'화면 클릭 → A/D · ←/→ 시점 전환';
}
function paintTeamCards(){
 const t=frame.telemetry;
 for(const i of [0,1]){
   const name='team'+team(i), card=$(name+'Report'),record=t?.teams?.[i];
   const para=txt=>{const p=document.createElement('p');p.textContent=txt;return p;};
   if(!record){
     const msg=frame.tick===0?'첫 틱부터 관측과 명령이 기록됩니다.':'이 리플레이에는 명령 기록이 없습니다.';
     $(name+'Summary').textContent=msg;card.replaceChildren();continue;
   }
   const {observation:o,orders,manualId}=record;
   $(name+'Summary').textContent=t.decisionTick+'틱 판단 · 적 '+o.visibleEnemies.length+'기 · 명령 '+orders.length+'개';
   const pos=p=>`[${p[0]+1}층 ${p[1]}, ${p[2]}]`;
   const units=u=>u.length?u.map(b=>label(b)+' '+pos(b.p)+(b.jailed?' (감금)':'')).join(' · '):'없음';
   const points=o.visiblePoints.length?o.visiblePoints.map(pos).join(' · '):'없음';
   const rows=document.createElement('ul');rows.className='orders';
   for(const order of orders){
     const li=document.createElement('li'),actor=o.allies.find(b=>b.id===order.id);
     li.textContent=(actor?label(actor):'기물 '+order.id)+' → '+pos(order.p)+(manualId===order.id?' · 직접 조작으로 대체':'');
     rows.append(li);
   }
   if(!orders.length){const li=document.createElement('li');li.textContent='없음';rows.append(li);}
   const items=[para(t.decisionTick+'틱 관측·명령 → '+frame.tick+'틱 결과'),para('아군: '+units(o.allies)),para('관측한 적: '+units(o.visibleEnemies)),para('관측한 포인트: '+points),para('감옥: '+o.prisons.map(pos).join(' · ')+' / 통행 정보: 공통 맵'),para('제출 목적지 (실제 이동·판정과 별도)')];
   if(manualId!==null)items.push(para('직접 조작 기물 '+manualId+'의 이동은 봇 명령과 별개입니다.'));
   card.replaceChildren(...items,rows);
 }
}
function commit(s,older=null,animate=false){
 const frameEffects=transitionEffects(frame,s,animate), keepFx=keepEffects(frame,s,animate);
 prev=older;frame=s;stamp=performance.now();fx.setFrame(s,frameEffects,stamp,keepFx);
 for(const b of s.bots)if(!actorMap.has(b.id))addActor(b);
 const keep=new Set();
 s.points.forEach(p=>{const id='point:'+key(p);keep.add(id);marker(id,p,'point')});
 s.prisons.forEach((p,t)=>{const id='jail:'+t+':'+key(p);keep.add(id);marker(id,p,'prison',t)});
 for(const [id,m] of objects)if(!keep.has(id)){m.removeFromParent();objects.delete(id);}
 paintHud();
}
function markStatus(s,isErr=false){$('status').textContent=s;$('status').style.color=isErr?'#ffae9b':'';}
function stop(){playing=false;clearTimeout(timeout);paintHud()}
function playTimer(){clearTimeout(timeout);if(playing)timeout=setTimeout(tick,Math.max(60,500/Number($('speed').value)));}
function stepArguments(){
 const p=playerId;if(p<0)return '';
 const q=new URLSearchParams({player:p}),b=frame.bots.find(a=>a.id===p);
 if(stairsQueued){
   stairsQueued=false;goal=null;q.set('dz',b.p[0]===0?1:-1);return '?'+q;
 }
 let m=movement;
 const directions={w:[0,-1],ArrowUp:[0,-1],s:[0,1],ArrowDown:[0,1],a:[-1,0],ArrowLeft:[-1,0],d:[1,0],ArrowRight:[1,0]};
 for(const k of [...keys].reverse())if(directions[k]){m=directions[k];break;}
 if(m){
   let [dx,dy]=m;goal=null;
   const kind=b.seeker?'seeker':'runner',angles=look[kind];
   if(layout==='grid'&&split==='cameras'&&selectedBot(kind)?.id===p){
     const a=actorMap.get(p).yaw+angles.yaw;
     // Movement remains relative to the view the player actually sees, not the queued turn.
     const screenYaw=angles.last===null?a:angles.seenYaw,axis=Math.round(screenYaw/(Math.PI/2));
     const [fx,fz]=[[0,1],[1,0],[0,-1],[-1,0]][(axis%4+4)%4];
     const x=-dy*fx-dx*fz,z=-dy*fz+dx*fx;dx=x;dy=z;
     // Preserve viewing axis while the model turns toward the displacement on the next state.
     if(open([b.p[0],b.p[1]+dx,b.p[2]+dy],roleGate(b.seeker,frame.rules)))angles.yaw=a-Math.atan2(dx,dy);
   }
   q.set('dx',dx);q.set('dy',dy);return '?'+q;
 }
 if(goal&&!eq(goal,b.p)){q.set('floor',goal[0]);q.set('x',goal[1]);q.set('y',goal[2]);}
 return '?'+q;
}
async function tick(){
 if(pending||!frame)return;
 if(replay){
   if(index+1>=history.length){stop();return;}
   index++;commit(history[index],history[index-1],true);if(index+1>=history.length)stop();else playTimer();return;
 }
 if(frame.end){stop();return;}
 pending=true;const start=performance.now(),old=frame;
 try{
   const s=await req('step'+stepArguments(),'POST');
   if(s.tick>old.tick){history.push(s);index=history.length-1;}
   commit(s,old,true);
   if(s.end)stop();
 }catch(e){stop();markStatus('경기 진행 오류: '+e.message,true);}
 finally{pending=false;paintHud();if(playing)timeout=setTimeout(tick,Math.max(0,500/Number($('speed').value)-(performance.now()-start)));}
}
function setSetupError(text){
 const error=$('setupError');error.textContent=text;error.hidden=!text;
}
function openSetup(){
 const box=$('setup');if(!frame||pending||box.open)return;
 setupWasPlaying=playing;stop();keys.clear();movement=null;stairsQueued=false;setSetupError('');
 $('seed').value=frame.seed;
 for(const [id,active,fallback] of [['botA',activeProfiles.a,0],['botB',activeProfiles.b,2]]){
   const select=$(id);
   if([...select.options].some(option=>option.value===active))select.value=active;
   else select.selectedIndex=fallback;
 }
 $('player').value=String(playerId);box.showModal();$('botA').focus();
}
function cancelSetup(){
 if(pending)return;
 $('setup').close();
 if(setupWasPlaying){playing=true;paintHud();playTimer();}
}
async function beginMatch(){
 if(pending)return;
 const seed=Number($('seed').value),player=Number($('player').value),a=$('botA').value,b=$('botB').value;
 if(!a||!b){setSetupError('두 팀의 판단 알고리즘을 모두 선택하세요.');return;}
 if($('seed').value===''||!Number.isSafeInteger(seed)){setSetupError('시드는 정수로 입력하세요.');$('seed').closest('details').open=true;return;}
 setSetupError('');pending=true;paintHud();
 try{
   const params=new URLSearchParams({seed,botA:a,botB:b});
   const s=await req('reset?'+params,'POST');
   playerId=player;activeProfiles={a,b};history=[s];replay=false;index=0;goal=null;stairsQueued=false;keys.clear();
   resetLook('seeker');resetLook('runner');
   if(player>=0){setLayout('grid');setSplit('cameras');focusPlayer(s,player);}
   commit(s);$('setup').close();markStatus('로컬 Java 서버 연결됨');
   playing=true;
 }catch(e){setSetupError('새 경기 오류: '+e.message);}
 finally{pending=false;paintHud();}
 if(playing)tick();
}
function resetLook(kind){Object.assign(look[kind],makeLook());}
function activatePov(kind){activePov=kind;}
function paintFeedFocus(kind){
 for(const [key,id] of viewPanes)$(id).toggleAttribute('data-active',key===kind);
 if(frame)paintLayoutHint();
}
function cycleFeed(kind,step){
 const select=$(feedIds[kind]),n=select.options.length;
 if(!n)return;
 select.selectedIndex=(select.selectedIndex+step+n)%n;
 select.onchange?.();
}
function focusPlayer(state,id){
 const b=state.bots.find(unit=>unit.id===id);if(!b)return;
 const kind=b.seeker?'seeker':'runner',select=$(povIds[kind]);
 if(select.value!==String(id))resetLook(kind);
 select.value=String(id);activatePov(kind);
}
function syncLayout(){
 const grid=layout==='grid',teams=grid&&split==='teams';
 el.dataset.layout=layout;el.dataset.split=split;
 if((!grid||teams)&&viewPanes.some(([,id])=>document.activeElement===$(id)))el.focus({preventScroll:true});
 $('splitModes').hidden=!grid;$('teamGrid').hidden=!teams;
 $('cctvWall').hidden=layout!=='cctvAll';
 $('viewGrid').hidden=!grid||teams;$('teamCards').hidden=!teams;
 for(const btn of $('modes').querySelectorAll('button'))btn.setAttribute('aria-pressed',String(btn.dataset.view===layout));
 for(const btn of $('splitModes').querySelectorAll('button'))btn.setAttribute('aria-pressed',String(btn.dataset.split===split));
 paintHud();
}
function setSplit(next){
 if(next!=='teams'&&next!=='cameras')return;
 split=next;drag=null;
 if(next==='cameras'&&playerId>=0&&!replay)focusPlayer(frame,playerId);
 syncLayout();
}
function setLayout(next){
 if(!['overview','grid','cctvAll'].includes(next))return;
 const wallChanged=(layout==='cctvAll')!==(next==='cctvAll');
 layout=next;drag=null;
 if(wallChanged){
   wallLast=-Infinity;keys.clear();movement=null;stairsQueued=false;
   renderer.setPixelRatio(Math.min(devicePixelRatio,next==='cctvAll'?1.25:1.75));
 }
 if(next==='grid'&&split==='cameras'&&playerId>=0&&!replay)focusPlayer(frame,playerId);
 syncLayout();
}
function telemetryValid(t,tick,rules){
 if(t==null)return true;
 const units=(items,side)=>Array.isArray(items)&&items.length<=5&&items.every(u=>u&&Number.isInteger(u.id)&&u.id>=0&&u.id<10&&u.team===side&&Math.floor(u.id/5)===side&&u.seeker===(u.id%5<2)&&typeof u.jailed==='boolean'&&unitPosition(u.p,u.seeker,rules));
 const posList=(items,max)=>Array.isArray(items)&&items.length<=max&&items.every(posValid);
 return t.decisionTick===tick-1&&Array.isArray(t.teams)&&t.teams.length===2&&t.teams.every((part,side)=>{
   if(!part?.observation)return false;
   const o=part.observation, inTeam=id=>Number.isInteger(id)&&id>=0&&id<10&&Math.floor(id/5)===side;
   // Users may have submitted a blocked destination. Display it as a submitted order, not a successful move.
   return units(o.allies,side)&&units(o.visibleEnemies,1-side)&&posList(o.visiblePoints,12)&&posList(o.prisons,2)&&[o.seekerOnly,o.runnerOnly].every(gates=>gates==null||Array.isArray(gates)&&gates.length<=4&&gates.every(p=>open(p,true)&&!open(p)))&&
    (part.manualId===null||inTeam(part.manualId))&&Array.isArray(part.orders)&&part.orders.length<=5&&part.orders.every(r=>r&&inTeam(r.id)&&Array.isArray(r.p)&&r.p.length===3&&r.p.every(Number.isInteger));
 });
}
function valid(s){
 return !!s&&Number.isInteger(s.tick)&&s.tick>=0&&s.tick<=360&&Number.isSafeInteger(s.seed)&&['','A WIN','B WIN','DRAW'].includes(s.end)&&
 Array.isArray(s.score)&&s.score.length===2&&s.score.every(v=>Number.isInteger(v)&&v>=0)&&Array.isArray(s.bots)&&s.bots.length===10&&
 new Set(s.bots.map(b=>b?.id)).size===10&&s.bots.every(b=>b&&Number.isInteger(b.id)&&b.id>=0&&b.id<10&&b.team===Math.floor(b.id/5)&&b.seeker===(b.id%5<2)&&typeof b.jailed==='boolean'&&unitPosition(b.p,b.seeker,s.rules))&&
 Array.isArray(s.points)&&s.points.length<=12&&s.points.every(posValid)&&Array.isArray(s.prisons)&&s.prisons.length===2&&s.prisons.every(posValid)&&
 Array.isArray(s.vision)&&s.vision.length===2&&s.vision.every(v=>Array.isArray(v)&&v.length<=2106&&v.every(posValid))&&(s.rules==null||typeof s.rules.seekerWalls==='boolean'&&typeof s.rules.bodyBlocking==='boolean'&&(s.rules.runnerWalls==null||typeof s.rules.runnerWalls==='boolean'&&!(s.rules.runnerWalls&&s.rules.seekerWalls))&&(s.rules.seekerMovePercent==null||[100,110].includes(s.rules.seekerMovePercent)))&&telemetryValid(s.telemetry,s.tick,s.rules)&&effectsAreValid(s.effects,posValid);
}
function unitPosition(p,seeker,rules){return Array.isArray(p)&&p.length===3&&p.every(Number.isInteger)&&open(p,roleGate(seeker,rules))}
function posValid(p){return unitPosition(p,false,false)}
$('modes').onclick=e=>{const t=e.target.closest('[data-view]');if(t&&frame)setLayout(t.dataset.view)};
$('splitModes').onclick=e=>{const t=e.target.closest('[data-split]');if(t&&frame)setSplit(t.dataset.split);};
$('floorRow').onclick=e=>{
 const tile=e.target.closest('button[data-floor]'),next=tile?.dataset.floor;
 if(!frame||!['0','1','both'].includes(next))return;
 floorChoice=next;
 for(const button of $('floorRow').querySelectorAll('button[data-floor]'))button.setAttribute('aria-pressed',String(button===tile));
 paintHud();
};
$('cctvView').oncontextmenu=e=>{
 if(layout!=='grid'||split!=='cameras'||!selectedCam())return;
 e.preventDefault();
 if(drag?.pointerId!=null&&el.hasPointerCapture(drag.pointerId))el.releasePointerCapture(drag.pointerId);
 setLayout('cctvAll');
 wallCells[Number($('cameraSelect').value)]?.button.focus({preventScroll:true});
};
$('vision').onchange=e=>{vision=e.target.value;paintHud()};
$('teamVisionToggle').onchange=paintHud;
$('cameraSelect').onchange=()=>{drag=null;paintHud()};
$('ptzToggle').onclick=()=>{if(!hasPtz())return;ptzMode=!ptzMode;drag=null;paintPtz();};
$('ptzPad').onclick=e=>{
 const cmd=e.target.closest('[data-ptz]')?.dataset.ptz;if(!cmd)return;
 const pan={left:[-.11,0],right:[.11,0],up:[0,-.11],down:[0,.11]};
 if(cmd==='home')adjustPtz('home');else if(pan[cmd])adjustPtz('pan',...pan[cmd]);else adjustPtz('zoom',cmd==='in'?.25:-.25);
};
for(const [kind,id] of Object.entries(povIds)){
 $(id).onchange=()=>{resetLook(kind);activatePov(kind);paintHud();};
}
for(const [kind,id] of viewPanes){
 const pane=$(id);
 pane.tabIndex=0;
 const title=kind==='cctv'?'CCTV':kind==='seeker'?'술래 1인칭':'도망자 1인칭';
 pane.setAttribute('aria-label',title+' 화면, A/D 또는 좌우 화살표로 대상 변경, Escape로 선택 해제'+(kind==='cctv'?', 우클릭으로 전체 CCTV 보기':''));
 pane.onfocus=()=>{keys.clear();if(kind!=='cctv')activatePov(kind);paintFeedFocus(kind);};
 pane.onblur=()=>paintFeedFocus();
}
$('speed').onchange=playTimer;
$('play').onclick=()=>{if(!frame)return;if(playing){stop();return;}if(!replay&&frame.tick===0){openSetup();return;}if(replay&&index>=history.length-1){index=0;commit(history[0]);}playing=true;paintHud();tick();};
$('step').onclick=()=>{stop();tick()};
$('reset').onclick=openSetup;$('setupStart').onclick=beginMatch;$('setupClose').onclick=cancelSetup;
$('botA').onchange=$('botB').onchange=paintHud;
$('setup').addEventListener('cancel',e=>{e.preventDefault();cancelSetup();});
$('setup').addEventListener('keydown',e=>{if(e.key==='Enter'&&e.target.tagName==='INPUT'){e.preventDefault();beginMatch();}});
$('scrub').oninput=()=>{
 if(pending||!frame)return;const requested=Number($('scrub').value);stop();replay=true;index=requested;commit(history[index],history[index-1]);markStatus('리플레이 · 새 경기로 직접 참가');
};
$('save').onclick=()=>{
 const link=document.createElement('a'),url=URL.createObjectURL(new Blob([JSON.stringify(history)],{type:'application/json'}));
 link.href=url;link.download='crossbase-'+history[0].seed+'.json';link.click();setTimeout(()=>URL.revokeObjectURL(url),1500);
};
$('open').onclick=()=>$('file').click();
$('file').onchange=async()=>{
 const f=$('file').files[0];$('file').value='';if(!f)return;
 stop();try{
   if(f.size>25*1024*1024)throw Error('파일이 너무 큽니다.');
   const h=JSON.parse(await f.text());
   if(!Array.isArray(h)||h.length<1||h.length>361||!h.every((s,i)=>valid(s)&&s.tick===i&&s.seed===h[0].seed&&(!s.end||i===h.length-1)))throw Error('교차 기지 경기 기록 형식이 아닙니다.');
   history=h;replay=true;index=0;goal=null;commit(h[0]);markStatus('리플레이 불러옴');
 }catch(e){markStatus('리플레이 오류: '+e.message,true);}
};
const watched=new Set('w a s d e q r ArrowUp ArrowDown ArrowLeft ArrowRight'.split(' '));
const feedSteps={a:-1,ArrowLeft:-1,d:1,ArrowRight:1},feedKeys=new Set();
addEventListener('keydown',e=>{
 if(layout==='cctvAll'||$('setup').open||e.altKey||e.ctrlKey||e.metaKey||['INPUT','SELECT','TEXTAREA','BUTTON'].includes(e.target?.tagName))return;
 const k=e.key.length===1?e.key.toLowerCase():e.key,feed=focusedFeed();
 if(feed&&k==='Escape'){e.preventDefault();keys.clear();el.focus({preventScroll:true});return;}
 if(Object.hasOwn(feedSteps,k)&&(feed||feedKeys.has(k))){
   e.preventDefault();keys.delete(k);
   if(feed&&!e.repeat&&!feedKeys.has(k)){feedKeys.add(k);cycleFeed(feed,feedSteps[k]);}
   return;
 }
 if(!watched.has(k))return;
 if(playerId>=0&&!replay||(layout==='grid'&&(k==='q'||k==='r')))e.preventDefault();
 if(k==='e'&&!e.repeat&&!replay)stairsQueued=true;
 if(layout==='grid'&&split==='cameras'&&feed!=='cctv'&&(k==='q'||k==='r'))look[activePov].yaw+=(k==='q'?.14:-.14);
 keys.add(k);
});
addEventListener('keyup',e=>{const k=e.key.length===1?e.key.toLowerCase():e.key;keys.delete(k);feedKeys.delete(k);});
addEventListener('blur',()=>{keys.clear();feedKeys.clear();movement=null;if(focusedFeed())el.focus({preventScroll:true});});
el.addEventListener('pointerdown',e=>{
 if(e.button!==0||layout==='cctvAll')return;
 const dir=e.target.closest('[data-m]');
 if(dir){movement=dir.dataset.m.split(',').map(Number);dir.setPointerCapture(e.pointerId);return;}
 if(e.target.closest('button,select,.tile-bar'))return;
 const tile=e.target.closest('.tile-surface'),feed=viewPanes.find(([,id])=>$(id)===tile);
 const inFeedGrid=layout==='grid'&&split==='cameras';
 if(inFeedGrid&&feed)$(feed[1]).focus({preventScroll:true});
 if(inFeedGrid&&!feed)return;
 if(inFeedGrid&&feed[0]==='cctv'&&(!ptzMode||!hasPtz()))return;
 const kind=inFeedGrid?feed[0]:undefined;
 drag={kind,pointerId:e.pointerId,lastX:e.clientX,lastY:e.clientY,dist:0};
 el.setPointerCapture(e.pointerId);
});
el.addEventListener('pointermove',e=>{
 if(!drag)return;const dx=e.clientX-drag.lastX,dy=e.clientY-drag.lastY;drag.lastX=e.clientX;drag.lastY=e.clientY;drag.dist+=Math.abs(dx)+Math.abs(dy);
 if(!drag.kind){viewYaw-=dx*.008;pitch=clamp(pitch+dy*.006,.49,1.55);}
 else if(drag.kind==='cctv'){
   const r=$('cctvView').getBoundingClientRect(),zoom=activeCrop(selectedCam()).zoom;
   adjustPtz('pan',-dx/Math.max(1,r.width)/zoom,-dy/Math.max(1,r.height)/zoom);
 }else{const a=look[drag.kind];a.yaw-=dx*.006;a.pitch=clamp(a.pitch-dy*.0045,-.94,.72);}
});
function released(e){
 movement=null;if(!drag)return;const click=drag.dist<5&&e.type==='pointerup';drag=null;
 if(!click||layout!=='overview'||floorChoice==='both'||playerId<0||replay||!camera)return;
 const r=el.getBoundingClientRect();pointer.set((e.clientX-r.left)*2/r.width-1,1-(e.clientY-r.top)*2/r.height);
 ray.setFromCamera(pointer,camera);plane.constant=-Number(floorChoice)*3.2;
 if(ray.ray.intersectPlane(plane,tmp)){const p=[Number(floorChoice),Math.round(tmp.x+19),Math.round(tmp.z+13)];if(open(p,roleGate(frame.bots.find(u=>u.id===playerId)?.seeker,frame.rules))){goal=p;markStatus('목적지 지정 · '+floorName(p[0])+' ('+p[1]+', '+p[2]+')');}}
}
el.addEventListener('pointerup',released);el.addEventListener('pointercancel',released);
$('touch').addEventListener('click',e=>{if(e.target.closest('[data-action=stairs]'))stairsQueued=true});
el.addEventListener('wheel',e=>{
 if(e.target.closest('#cctvView')&&ptzMode&&hasPtz()&&e.deltaY){e.preventDefault();adjustPtz('zoom',e.deltaY<0?.15:-.15);return;}
 if(layout==='cctvAll'||(layout==='grid'&&split==='cameras'))return;e.preventDefault();viewRadius=clamp(viewRadius+e.deltaY*.025,19,76);},{passive:false});
(async()=>{
 try{
   const [m,s,bots]=await Promise.all([req('map'),req('state'),req('profiles')]);
   [raw,frame]=[m,s];init3d();
   activeProfiles={a:bots.a,b:bots.b};
   profileNames=new Map(bots.options.map(bot=>[bot.id,bot.label.split(' · ')[0]]));
   for(const [selector,active] of [['botA',bots.a],['botB',bots.b]]){
     const select=$(selector),examples=document.createElement('optgroup'),custom=document.createElement('optgroup');
     examples.label='기본 제공 전략';custom.label='실습 코드';
     for(const bot of bots.options)(bot.custom?custom:examples).append(new Option(bot.label,bot.id));
     select.append(examples,custom);
     if(bots.options.some(bot=>bot.id===active))select.value=active;
     else select.selectedIndex=selector==='botA'?0:2;
   }
   frame.bots.forEach(b=>{$(povIds[b.seeker?'seeker':'runner']).append(new Option(label(b),b.id));$('player').append(new Option(label(b)+' 직접 조작',b.id));});
   activatePov(activePov);
   $('seed').value=frame.seed;
   history=frame.tick?await req('replay'):[frame];index=history.length-1;commit(frame);
   markStatus('로컬 Java 서버 연결됨');
   if(frame.tick===0)openSetup();
 }catch(e){markStatus('실행 오류: '+e.message,true);console.error(e);}
})();
