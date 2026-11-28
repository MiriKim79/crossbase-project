// A digital crop: the original sensor, camera position and watchable world never change.
const clamp=(v,lo,hi)=>Math.max(lo,Math.min(v,hi));
export const cropEnabled=(layout,split,vision,player)=>layout==='grid'&&split==='cameras'&&vision==='all'&&player<0;
export const homeCrop=()=>({x:.5,y:.5,zoom:1});
export function editCrop(crop,cmd,x=0,y=0){
 if(cmd==='home')return homeCrop();
 const zoom=clamp(crop.zoom+(cmd==='zoom'?x:0),1,3),r=.5/zoom;
 return {zoom,x:clamp(crop.x+(cmd==='pan'?x:0),r,1-r),y:clamp(crop.y+(cmd==='pan'?y:0),r,1-r)};
}
export function applyCrop(camera,w,h,crop){
 if(!crop||crop.zoom===1){if(camera.view?.enabled)camera.clearViewOffset();return;}
 const width=w/crop.zoom,height=h/crop.zoom;
 camera.setViewOffset(w,h,crop.x*w-width/2,crop.y*h-height/2,width,height);
}

