import {effectVisible,fxKey} from './fx-state.mjs';
const preset={
 capture:{color:'#ffd098',glyph:'×',word:'포획',sides:4,life:700},
 jail:{color:'#cbd5ef',glyph:'▣',word:'감금',sides:4,life:710},
 rescue:{color:'#99ffdd',glyph:'↗',word:'구출',sides:28,life:820},
 point:{color:'#ffe38a',glyph:'✦',word:'',sides:6,life:670},
};
export function createEffects(T,scene,world){
 const tex=new Map();
 const geometries=new Map();
 const reduced=matchMedia('(prefers-reduced-motion: reduce)');
 const slots=[], used=[];
 function badge(title,accent){
   const key=title+accent;
   if(!tex.has(key)){
     const canvas=document.createElement('canvas');canvas.width=256;canvas.height=80;
     const c=canvas.getContext('2d');
     c.fillStyle='#101824';c.strokeStyle=accent;c.lineWidth=4;
     c.beginPath();if(c.roundRect)c.roundRect(5,8,246,64,16);else c.rect(5,8,246,64);
     c.fill();c.stroke();c.textAlign='center';c.textBaseline='middle';
     c.font='bold 36px system-ui, sans-serif';c.fillStyle=accent;c.fillText(title,128,42,230);
     const t=new T.CanvasTexture(canvas);t.colorSpace=T.SRGBColorSpace;tex.set(key,t);
   }
   return tex.get(key);
 }
 const markerGeom=new T.TorusGeometry(.44,.025,5,8).rotateX(-Math.PI/2);
 const dome=[];
 for(let i=0;i<2;i++){
   const group=new T.Group(), ring=new T.Mesh(markerGeom,new T.MeshBasicMaterial({color:i===0?0x7be6df:0xffc883,transparent:true,opacity:.72,depthWrite:false}));
   ring.position.y=.055;
   const sprite=new T.Sprite(new T.SpriteMaterial({transparent:true,depthWrite:false,toneMapped:false,opacity:.91}));
   sprite.position.y=1.32;sprite.scale.set(1.53,.39,1);
   group.add(ring,sprite);group.visible=false;scene.add(group);dome.push({group,sprite,p:null,team:i,count:0});
 }
 function getSlot(i){
   if(!slots[i]){
     const group=new T.Group();
     const ring=new T.Mesh(markerGeom,new T.MeshBasicMaterial({transparent:true,depthWrite:false,toneMapped:false}));
     const sprite=new T.Sprite(new T.SpriteMaterial({transparent:true,depthWrite:false,toneMapped:false}));
     group.add(ring,sprite);group.visible=false;scene.add(group);
     slots[i]={group,ring,sprite};
   }
   return slots[i];
 }
 function setFrame(snapshot,events,now,keep=false){
   for(const m of dome){
     m.p=snapshot.prisons[m.team];m.group.position.copy(world(m.p));
     m.count=snapshot.bots.filter(b=>b.team===m.team&&b.jailed).length;
     if(m.count){
       const t=badge('▣ '+(m.team===0?'A':'B')+' ×'+m.count,m.team===0?'#8af5e6':'#ffd098');
       if(m.sprite.material.map!==t){m.sprite.material.map=t;m.sprite.material.needsUpdate=true;}
     }
   }
   for(let i=used.length-1;i>=0;i--){
     const x=used[i];if(!keep||now-x.start>=x.cfg.life){x.slot.group.visible=false;used.splice(i,1);}
   }
   const merged=new Map();
   const originTeams=snapshot.vision?.map(list=>new Set(list.map(fxKey)));
   for(const event of events){
     const key=[event.type,event.team,...event.p].join(',');
     const seen=merged.get(key);
     if(seen){seen.count++;seen.points+=event.points;}
     else merged.set(key,{...event,count:1});
   }
   for(const e of merged.values()){
     if(used.length>=24){const old=used.shift();old.slot.group.visible=false;}
     let index=0;while(slots[index]&&used.some(x=>x.slot===slots[index]))index++;
     const cfg=preset[e.type], slot=getSlot(index);
     slot.group.position.copy(world(e.p));slot.ring.position.y=.077;
     slot.ring.material.color.set(cfg.color);
     if(!geometries.has(cfg.sides)){
       geometries.set(cfg.sides,new T.TorusGeometry(.5,.038,6,cfg.sides).rotateX(-Math.PI/2));
     }
     slot.ring.geometry=geometries.get(cfg.sides);
     const pts=e.points?' +'+e.points:'', multi=e.count>1&&e.type!=='point'?' ×'+e.count:'';
     const letter=e.team===0?'A':'B';
     const title=cfg.word?cfg.glyph+' '+letter+' '+cfg.word+pts+multi:cfg.glyph+' '+letter+pts;
     const mat=slot.sprite.material,t=badge(title,cfg.color);
     if(mat.map!==t){mat.map=t;mat.needsUpdate=true;}
     used.push({e,cfg,slot,start:now,originTeams,origin:snapshot});
   }
 }
 function paint(now,f,scope){
   for(const m of dome){
     m.group.visible=!!m.p&&m.count>0&&effectVisible(m.p,f,scope,m.team);
   }
   for(const {e,cfg,slot,start,originTeams,origin} of used){
     const t=Math.max(0,(now-start)/cfg.life);
     const visible=t<1&&effectVisible(e.p,f,scope)&&
       (!scope.vision||!originTeams||originTeams[scope.team].has(fxKey(e.p)))&&
       (!scope.originSensor||scope.originSensor(e.p,origin));
     slot.group.visible=visible;if(!visible)continue;
     const settle=reduced.matches?0:t, fade=Math.min(1,(1-t)*2.6);
     const size=e.type==='rescue'?.66+.73*settle:e.type==='capture'?.55+1.15*settle:.54+.55*settle;
     slot.ring.scale.setScalar(size);slot.ring.rotation.y=e.type==='capture'?Math.PI/4:0;
     slot.ring.material.opacity=(e.type==='jail'?.45:.86)*fade;
     slot.sprite.position.set(0,(e.type==='jail'?1.77:e.type==='rescue'?1.33:.98)+.53*settle,0);
     slot.sprite.scale.set(e.type==='point'?1.35:1.9,.43,1);slot.sprite.material.opacity=fade;
   }
 }
 return {setFrame,paint};
}
