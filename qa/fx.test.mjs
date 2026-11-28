import assert from 'node:assert/strict';
import * as T from '../web/vendor/three.module.js';
import {effectVisible,effectsAreValid,transitionEffects,keepEffects} from '../web/fx-state.mjs';
import {createEffects} from '../web/effects.mjs';
import fs from 'node:fs';

const p=[0,4,5], jail=[1,6,5], hide={team:1,vision:new Set()}, reveal={team:0,vision:new Set(['0,4,5'])};
const capture={type:'capture',team:1,p,bot:2,points:5}, point={type:'point',team:0,p,bot:-1,points:1};
const rescue={type:'rescue',team:0,p:jail,bot:2,points:0}, arrival={type:'jail',team:0,p:jail,bot:2,points:0};
const old={seed:7,tick:8}, now={seed:7,tick:9,prisons:[jail,[1,32,5]],bots:[{team:0,jailed:true}],effects:[capture,arrival]};
assert.deepEqual(transitionEffects(old,now,true),[capture,arrival]);
for(const [prev,next,run] of [[old,now,false],[now,now,true],[{...old,tick:3},now,true],[{...old,seed:8},now,true],[old,{seed:7,tick:9},true]]){
 assert.deepEqual(transitionEffects(prev,next,run),[]);
}
assert(keepEffects(old,now,true)&&keepEffects(now,now,true));
assert(!keepEffects(now,{...now,tick:7},true)&&!keepEffects(old,now,false)&&!keepEffects({...old,seed:8},now,true));
assert(effectVisible(p,'both',reveal)&&!effectVisible(p,'both',hide)&&!effectVisible(p,'1',reveal));
assert(!effectVisible(p,'both',{sensor:()=>false}));
assert(effectVisible(jail,'both',{...hide,team:0},0)&&!effectVisible(jail,'both',hide,0));
const isPos=p=>Array.isArray(p)&&p.length===3&&p.every(Number.isInteger);
assert(effectsAreValid([capture,arrival,point,rescue],isPos)&&effectsAreValid(undefined,isPos));
assert(!effectsAreValid([{...point,points:99}],isPos)&&!effectsAreValid([{...rescue,team:1}],isPos));
assert(!effectsAreValid(Array(25).fill(point),isPos));

// Build the real Three scene graph with a minimal Canvas2D shim; no browser or GPU involved.
const labels=[];
globalThis.document={createElement:()=>({getContext:()=>({
 beginPath(){},roundRect(){},rect(){},fill(){},stroke(){},fillText(s){labels.push(s);}
})})};
globalThis.matchMedia=()=>({matches:true});
const scene=new T.Scene(), fx=createEffects(T,scene,p=>new T.Vector3(p[1],p[0]*3.2,p[2]));
const visible=()=>scene.children.filter(o=>o.visible);
fx.setFrame(now,transitionEffects(old,now,true),0,true);
fx.paint(100,'both',{});assert.equal(visible().length,3);
fx.paint(100,'both',hide);assert.equal(visible().length,0,'prior pane does not leak visible objects');
fx.paint(100,'1',{...hide,team:0});assert.equal(visible().length,1,'friendly cage indicator persists without local events');
assert(labels.includes('× B 포획 +5')&&labels.includes('▣ A ×1'));
const after={...now,tick:10,effects:[rescue],bots:[]};
fx.setFrame(after,[rescue],200,true);
fx.paint(250,'both',{});assert.equal(visible().length,3,'bursts stay available across contiguous frames');
assert(labels.includes('↗ A 구출')&&!labels.includes('↗ A 구출 +0'));
fx.paint(1050,'both',{});assert.equal(visible().length,0,'bursts expire');
fx.setFrame(now,[],1070,false);fx.paint(1070,'both',{});assert.equal(visible().length,1,'scrub restores persistent jail only');
fx.setFrame({...now,vision:[[],[p]]},[capture],1080,false);
fx.paint(1085,'0',reveal);assert.equal(visible().length,0,'a later sighting does not reveal a previously unseen effect');
fx.paint(1086,'0',{sensor:()=>true,originSensor:()=>false});assert.equal(visible().length,0,'only effects seen at origin are visible in POV');
fx.setFrame({...now,seed:9,tick:0,bots:[],effects:[]},[],1100,false);fx.paint(1120,'both',{});assert.equal(visible().length,0,'reset clears old effects');
if(process.argv.length===4){
 const [before,after]=process.argv.slice(2).map(p=>JSON.parse(fs.readFileSync(p,'utf8')));
 const counts={capture:0,jail:0,rescue:0,point:0};
 for(const {effects,...frame} of after){assert(effectsAreValid(effects,isPos));for(const x of effects)counts[x.type]++;}
 assert.deepEqual(after.map(({effects,...frame})=>frame),before);
 assert(Object.values(counts).every(n=>n>0));
 assert.equal(after.length,361); assert.deepEqual(after.at(-1).score,[21,30]);
 console.log('360-tick R6/R7 rule, observation, decision and score parity; exact typed events',counts);
}
console.log('FX contract, visibility, visually disjoint panes, persistent/duplicate/seek/reset/expiry and scene graph PASS');
