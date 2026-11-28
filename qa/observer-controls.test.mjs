import assert from 'node:assert/strict';
import * as T from '../web/vendor/three.module.js';
import {cropEnabled,homeCrop,editCrop,applyCrop} from '../web/observer-controls.mjs';
const p=new T.PerspectiveCamera(72,2),initial=p.projectionMatrix.clone();
assert.equal(cropEnabled('grid','cameras','all',-1),true);
for(const v of [['overview','cameras','all',-1],['cctvAll','cameras','all',-1],['grid','teams','all',-1],['grid','cameras','0',-1],['grid','cameras','1',-1],['grid','cameras','all',0]])assert.equal(cropEnabled(...v),false);
const bound=editCrop(editCrop(homeCrop(),'zoom',9),'pan',5,-5);
assert.equal(bound.zoom,3);
for(const x of [bound,editCrop(bound,'pan',-8,9),editCrop(bound,'zoom',-1.5)]){
 applyCrop(p,800,400,x);
 assert.ok(p.view.offsetX>=-1e-9&&p.view.offsetY>=-1e-9);
 assert.ok(p.view.offsetX+p.view.width<=800+1e-9&&p.view.offsetY+p.view.height<=400+1e-9);
 assert.ok(!p.projectionMatrix.equals(initial));
}
applyCrop(p,800,400,null);
assert.ok(p.projectionMatrix.equals(initial));assert.deepEqual(editCrop(bound,'home'),homeCrop());
console.log('PASS: crop limits, Three.js projection restore and spectator gating');

