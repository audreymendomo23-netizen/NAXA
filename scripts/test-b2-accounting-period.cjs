"use strict";
const test=require("node:test"),assert=require("node:assert/strict"),fs=require("node:fs"),path=require("node:path"),ts=require("typescript");
const source=fs.readFileSync(path.join(__dirname,"../src/lib/compta/accounting-period.ts"),"utf8");
const compiled=ts.transpileModule(source,{compilerOptions:{module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2022}}).outputText;
const api={};new Function("exports",compiled)(api);
test("Cameroon civil day uses exclusive next midnight",()=>{const p=api.accountingPeriod("2026-12-02","2026-12-02");assert.equal(p.from,"2026-12-01T23:00:00.000Z");assert.equal(p.until,"2026-12-02T23:00:00.000Z");assert.equal(p.invalid,false);});
test("invalid and reversed dates fail instead of silently widening query",()=>{for(const [a,b] of [["2026-02-30",null],["2026-12-03","2026-12-02"],["bad",null],[null,"2026-04-31"]])assert.equal(api.accountingPeriod(a,b).invalid,true);assert.equal(api.accountingPeriod("2028-02-29","").invalid,false);});
test("source cap and unknown total never claim completeness",()=>{for(const [count,loaded] of [[5000,1000],[null,0],[undefined,10],[20,21]])assert.equal(api.accountingSourceIncomplete(count,loaded),true);assert.equal(api.accountingSourceIncomplete(0,0),false);assert.equal(api.accountingSourceIncomplete(1000,1000),false);});
