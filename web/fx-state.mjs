const kinds=new Set(['capture','jail','rescue','point']);
const validTeam=t=>t===0||t===1;
export const fxKey=p=>p.join(',');
export function effectsAreValid(e,posValid){
 return e==null||Array.isArray(e)&&e.length<=24&&e.every(x=>{
   if(!x||!kinds.has(x.type)||!validTeam(x.team)||!posValid(x.p)||!Number.isInteger(x.points))return false;
   if(x.type==='point')return x.bot===-1&&x.points===1;
   if(!Number.isInteger(x.bot)||x.bot<0||x.bot>9||x.bot%5<2)return false;
   const owner=Math.floor(x.bot/5);
   return x.type==='capture'?owner===1-x.team&&x.points===5:
     owner===x.team&&(x.type==='jail'?x.points===0:x.points>=0&&x.points<=3);
 });
}
export function keepEffects(current,next,animate){
 return !!(animate&&current&&next.seed===current.seed&&next.tick>=current.tick&&next.tick<=current.tick+1);
}
export function transitionEffects(current,next,animate){
 if(!animate||!current||next.seed!==current.seed||next.tick!==current.tick+1||
    !Array.isArray(next.effects))return [];
 return next.effects.slice(0,24);
}
export function effectVisible(p,f,scope={},ownJailTeam=-1){
 if(f!=='both'&&Number(f)!==p[0])return false;
 if(scope.sensor&&!scope.sensor(p))return false;
 if(scope.vision&&scope.team!==ownJailTeam&&!scope.vision.has(fxKey(p)))return false;
 return true;
}
