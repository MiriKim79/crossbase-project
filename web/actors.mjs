/** Crossbase robots. No imports, textures, network, or global THREE dependency.
 * createActor(THREE, team, role): feet y=0, forward +Z, height ~1.3.
 * Teams: A/teal/blue/cyan vs B/amber/orange. Case/space insensitive.
 * Taggers: seeker/tagger/chaser/hunter/술래; all other roles are runners.
 * poseActor takes phase in radians and never changes the root transform.
 */
export function normalizeActor(team, role) {
  const t=String(team??'A').trim().toLowerCase();
  const r=String(role??'runner').trim().toLowerCase();
  return {team:['b','amber','orange','team b','team_b'].includes(t)?'B':'A',
    role:['seeker','tagger','chaser','hunter','술래'].includes(r)?'tagger':'runner'};
}
// Primitive layout is also used for the editable GLB exports; every body part is separate.
export function actorLayout(team,role) {
 const n=normalizeActor(team,role), heavy=n.role==='tagger';
 const c={shell:n.team==='A'?0x27c9bb:0xffb442,dark:0x263648,white:0xf0f5eb,visor:0x101f32,light:0xe8ffff};
 const p=[];
 const add=(name,kind,size,pos,mat,parent=null,rot=[0,0,0])=>p.push({name,kind,size,pos,color:c[mat],parent,rot});
 const joint=(name,pos)=>p.push({name,kind:'group',pos,rot:[0,0,0]});
 joint('leftLeg',[-.16,.46,0]); joint('rightLeg',[.16,.46,0]);
 for(const [side,x] of [['left',-1],['right',1]]) {
  add(side+' thigh','box',[.13,.22,.14],[0,-.10,0],'dark',side+'Leg');
  add(side+' shin','box',[heavy?.18:.14,.19,.19],[0,-.29,0],'shell',side+'Leg');
  add(side+' boot','box',[heavy?.22:.18,.12,.30],[0,-.40,.055],'white',side+'Leg');
  joint(side+'Arm',[x*(heavy?.35:.25),.86,0]);
  add(side+' upper arm','box',[.13,.20,.15],[0,-.09,0],'dark',side+'Arm');
  add(side+' gauntlet','box',[heavy?.22:.13,.21,.20],[0,-.25,.02],'shell',side+'Arm');
 }
 add('hip','box',[.36,.14,.24],[0,.48,0],'dark');
 add('torso','box',[heavy?.56:.38,heavy?.39:.32,.28],[0,.74,0],'shell');
 add('chest panel','box',[heavy?.34:.24,.18,.035],[0,.77,.158],'dark');
 add('team beacon','box',[.075,.10,.025],[0,.79,.19],'light');
 add('neck','cylinder',[.08,.10,.08],[0,.99,0],'dark');
 add('head','box',[heavy?.43:.34,.25,.30],[0,1.115,0],'white');
 add('visor','box',[heavy?.35:.28,.085,.035],[0,1.13,.165],'visor');
 for(const x of [-.085,.085]) add('eye '+x,'box',[.035,.035,.015],[x,1.13,.19],'light');
 if(heavy){
  for(const x of [-.36,.36]) add('shoulder armor '+x,'box',[.20,.19,.30],[x,.91,0],'white');
  add('helmet crest','box',[.12,.065,.34],[0,1.263,0],'shell');
  add('capture backpack','box',[.31,.32,.18],[0,.78,-.22],'dark');
  // Wide, open scanner prongs make the catcher readable even in monochrome.
  for(const x of [-.11,.11]) add('scanner prong '+x,'box',[.055,.23,.07],[x,.94,-.31],'shell');
  add('capture cuff','cylinder',[.13,.09,.13],[0,-.34,.035],'white','rightArm');
 }else{
  // Narrow body, swept ears and fins give runners a distinctly lighter silhouette.
  for(const x of [-1,1]){
   add('antenna '+x,'box',[.045,.14,.055],[x*.15,1.255,-.025],'shell',null,[0,0,-x*.35]);
   add('back fin '+x,'box',[.07,.26,.12],[x*.14,.81,-.23],'white',null,[.35,0,-x*.28]);
  }
  add('speed stripe','box',[.035,.25,.02],[.10,.73,.157],'white');
 }
 return { ...n,parts:p };
}
export function createActor(THREE,team='A',role='runner') {
 const layout=actorLayout(team,role), root=new THREE.Group();
 root.name=`Crossbase_${layout.team}_${layout.role}`;
 const nodes={},materials=new Map();
 for(const p of layout.parts){
  let node;
  if(p.kind==='group') node=new THREE.Group();
  else {
   const s=p.size;
   const geo=p.kind==='cylinder'?new THREE.CylinderGeometry(s[0],s[2],s[1],8):new THREE.BoxGeometry(...s);
   if(!materials.has(p.color))materials.set(p.color,new THREE.MeshStandardMaterial({color:p.color,roughness:.72,metalness:.12}));
   node=new THREE.Mesh(geo,materials.get(p.color));node.castShadow=true;node.receiveShadow=true;
  }
  node.name=p.name;node.position.set(...p.pos);node.rotation.set(...p.rot);
  (p.parent?nodes[p.parent]:root).add(node);nodes[p.name]=node;
 }
 root.userData.crossbaseActor={team:layout.team,role:layout.role,nodes};
 return root;
}
export function poseActor(group,phase=0,moving=false,jailed=false){
 const a=group?.userData?.crossbaseActor;if(!a)return;
 const p=Number.isFinite(phase)?phase:0;
 const swing=moving&&!jailed?Math.sin(p)*.52:0;
 a.nodes.leftLeg.rotation.x=swing;a.nodes.rightLeg.rotation.x=-swing;
 a.nodes.leftArm.rotation.x=jailed?-.65:-swing*.7;
 a.nodes.rightArm.rotation.x=jailed?-.65:swing*.7;
 a.nodes.leftArm.rotation.z=jailed?-.18:0;
 a.nodes.rightArm.rotation.z=jailed?.18:0;
 // No cumulative scale, translation, or material mutations: reset is exact.
 a.nodes.head.rotation.x=jailed?.16:0;
}
