import assert from 'node:assert/strict';
import fs from 'node:fs';
import vm from 'node:vm';
const src=fs.readFileSync(new URL('../web/game.mjs',import.meta.url),'utf8');
const html=fs.readFileSync(new URL('../web/index.html',import.meta.url),'utf8');
assert.match(html,/A팀 판단 알고리즘/);assert.match(html,/B팀 판단 알고리즘/);
assert.match(html,/id="setupStart" class="primary" disabled>경기 시작/);
assert.match(src,/setupStart'\).disabled=pending\|\|!\$\('botA'\).value\|\|!\$\('botB'\).value/);
const nodes={seed:{value:'73199'},player:{value:'-1'},botA:{value:'student'},botB:{value:''},setup:{close(){calls.push('close')}}};
const calls=[],initial={tick:0};
const ctx={$:id=>nodes[id],URLSearchParams,keys:new Set(),pending:false,playing:false,index:-1,
 setSetupError:s=>calls.push('error:'+s),paintHud(){},resetLook(){},markStatus(){},
 req:async(path,method)=>{calls.push(method+' '+path);return initial;},
 commit:s=>{assert.equal(s,initial);calls.push('commit')},tick:()=>calls.push('step')};
vm.runInNewContext(src.slice(src.indexOf('async function beginMatch('),src.indexOf('function resetLook(')),ctx);
await ctx.beginMatch();assert.deepEqual(calls,['error:두 팀의 판단 알고리즘을 모두 선택하세요.']);
calls.length=0;ctx.pending=true;nodes.botB.value='baseline';await ctx.beginMatch();assert.deepEqual(calls,[]);
ctx.pending=false;await ctx.beginMatch();
assert.deepEqual(calls,['error:','POST reset?seed=73199&botA=student&botB=baseline','commit','close','step']);
assert.equal(ctx.activeProfiles.a,'student');assert.equal(ctx.activeProfiles.b,'baseline');
console.log('PASS: pregame rejects missing or pending algorithm choice; selected A/B reset precedes first step');