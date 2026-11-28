/* A single scene/canvas presents all fixed sensors without advancing the game. */
export const wallDrawDue=(previous,now)=>now-previous>=1000/20;

export function createCctvWall(doc,container,cameras,onSelect){
 const cells=cameras.map((cam,index)=>{
   const button=doc.createElement("button");button.type="button";button.className="cctv-cell";
   button.dataset.team=String(cam.team);
   const team=cam.team===0?"A":"B", floor=cam.floor+1, code=String(index+1).padStart(2,"0");
   const tag=doc.createElement("b");tag.textContent="C"+code+" · "+floor+"층 · "+team;
   button.setAttribute("aria-label","CCTV "+code+", "+floor+"층 "+team+"팀, 선택 시 확대");
   button.append(tag);button.onclick=()=>onSelect(index);
   return {button,cam};
 });
 container.replaceChildren(...cells.map(c=>c.button));return cells;
}

export function paintCctvWall(renderer,host,cells,render){
 renderer.clear();renderer.setScissorTest(true);
 try{
   for(const {button,cam} of cells){
     const rect=button.getBoundingClientRect(),w=Math.round(rect.width),h=Math.round(rect.height);
     if(w<1||h<1)continue;
     const x=Math.round(rect.left-host.left),y=Math.round(host.bottom-rect.bottom);
     renderer.setViewport(x,y,w,h);renderer.setScissor(x,y,w,h);render(w,h,cam);
   }
 }finally{renderer.setScissorTest(false);}
}
