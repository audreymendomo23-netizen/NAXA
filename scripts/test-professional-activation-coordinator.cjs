const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");
const ts = require("typescript");
function load(name, resolve = require) {
  const source = fs.readFileSync(path.join(__dirname,"../src/lib/auth",name+".ts"),"utf8");
  const js = ts.transpileModule(source,{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;
  const mod = {exports:{}};
  vm.runInNewContext(js,{module:mod,exports:mod.exports,require:resolve,Buffer,Date,Uint8Array},{filename:name+".js"});
  return mod.exports;
}
const p = load("professional-activation");
const {ProfessionalActivationCoordinator} = load("professional-activation-coordinator",name =>
  name === "./professional-activation" ? p : name === "./pwned-passwords" ?
    {checkPwnedPassword:async()=>{throw Error("No external network in test")}} : require(name));
const key = "disposable-synthetic-test-key-not-used-in-production";
const fields = {identifier:"Jean237",password:"TestOnlyPassphrase8",confirmation:"TestOnlyPassphrase8"};
function fixture(options={}) {
  let now=1000000, calls=0, finishes=0;
  let record={accountId:"synthetic-account",challengeId:"synthetic-challenge",revision:0,state:"issued",attempts:0,
    codeDigest:p.activationCodeDigest(key,"synthetic-account","synthetic-challenge","000123"),
    codeExpiresAt:now+600000,invitationExpiresAt:now+259200000,grantDigest:null,grantExpiresAt:null};
  const store={
    findInitial:async alias=>alias==="nxjean"?{...record}:null,
    findChallenge:async id=>id===record.challengeId?{...record}:null,
    commitCode:async(before,after)=>{
      if(options.denyCommit||record.revision!==before.revision)return false;
      record={...after};return true;
    },
    claimSetup:async(before,after,alias)=>{
      if(record.revision!==before.revision)return "denied";
      if(options.collision)return "alias_unavailable";
      record={...after};return "claimed";
    },
    finishAfterProviderProof:async(account,id,revision)=>{
      finishes++;
      assert.equal(account,record.accountId);assert.equal(id,record.challengeId);
      if(options.denyFinish||record.revision!==revision||record.state!=="applying")return false;
      record={...record,state:"completed",revision:revision+1};return true;
    },
  };
  const credentials={
    requiresStrongerStaffPassword:async()=>!!options.strong,
    applyAndVerify:async(account,id,alias,password)=>{
      calls++;assert.equal(account,record.accountId);assert.equal(id,record.challengeId);
      assert.equal(alias,"jean237");assert.equal(password,fields.password);
      assert.equal(record.state,"applying");assert.equal(record.grantDigest,null);
      return options.failProvider?"unconfirmed":"verified";
    },
  };
  const coordinator=new ProfessionalActivationCoordinator(store,credentials,key,async()=>{
    if(options.passwordCheckFails)throw Error("offline");
    if(options.expireDuringCheck)now+=301000;
    return {compromised:!!options.compromised};
  },()=>now);
  return {coordinator,record:()=>record,calls:()=>calls,finishes:()=>finishes};
}
test("persistent commit is required before granting setup; concurrent replay produces one grant",async()=>{
  const f=fixture();
  const results=await Promise.all([f.coordinator.exchange("NXJEAN","000123"),f.coordinator.exchange("NXJEAN","000123")]);
  assert.equal(results.filter(x=>x.ok).length,1);
  assert.equal(f.record().state,"setup");assert.equal(f.record().codeDigest,null);
  const denied=fixture({denyCommit:true});assert.equal((await denied.coordinator.exchange("NXJEAN","000123")).ok,false);
});
test("compromised, expired, colliding or unavailable passwords never reach provider",async()=>{
  for(const [options,code] of [[{compromised:true},"PASSWORD_COMPROMISED"],[{expireDuringCheck:true},"INVALID_ACTIVATION"],[{collision:true},"ALIAS_UNAVAILABLE"],[{passwordCheckFails:true},"UNAVAILABLE"]]){
    const f=fixture(options);const g=await f.coordinator.exchange("nxjean","000123");
    assert.equal(g.ok,true);const result=await f.coordinator.complete(g.challengeId,g.setupGrant,fields);
    assert.equal(result.ok,false);assert.equal(result.code,code);assert.equal(f.calls(),0);
  }
});
test("provider proof and persistent completion are both required; consumed grant cannot retry",async()=>{
  for(const options of [{},{failProvider:true},{denyFinish:true}]){
    const f=fixture(options);const g=await f.coordinator.exchange("nxjean","000123");
    const result=await f.coordinator.complete(g.challengeId,g.setupGrant,fields);
    const expected=!options.failProvider&&!options.denyFinish;
    assert.equal(result.ok,expected);assert.equal(f.calls(),1);
    assert.equal(f.record().state,expected?"completed":"applying");
    assert.equal((await f.coordinator.complete(g.challengeId,g.setupGrant,fields)).ok,false);
    assert.equal(f.calls(),1);
    if(options.failProvider)assert.equal(f.finishes(),0);
  }
});
