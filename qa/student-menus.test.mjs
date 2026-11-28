import assert from 'node:assert/strict';
import fs from 'node:fs';
import vm from 'node:vm';
const source=fs.readFileSync(new URL('../web/game.mjs', import.meta.url),'utf8');
const group=()=>({children:[],append(...x){this.children.push(...x)}});
const a=group(),b=group();
const options=['combined','pressure','rush','rescue','student'].map(id=>({id,label:id,custom:id==='student'}));
const ctx={bots:{a:'combined',b:'rush',options},$:id=>id==='botA'?a:b,document:{createElement:group},Option:class{constructor(label,value){Object.assign(this,{label,value})}}};
vm.runInNewContext(source.slice(source.indexOf("   for(const [selector,active]"),source.indexOf('   frame.bots.forEach')),ctx);
for(const [menu,selected] of [[a,'combined'],[b,'rush']]){
 assert.equal(menu.value,selected);assert.equal(menu.children[0].label,'기본 제공 전략');assert.equal(menu.children[1].label,'실습 코드');
 assert.deepEqual(menu.children[0].children.map(x=>x.value),['combined','pressure','rush','rescue']);
 assert.deepEqual(menu.children[1].children.map(x=>x.value),['student']);
}
console.log('PASS four supplied defaults and independent student group in both frontend menus');