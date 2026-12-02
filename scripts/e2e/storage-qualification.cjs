"use strict";
// Classify service failures separately from genuine authorization decisions.
// The only retry is a deterministic upsert to an isolated E2E object.
async function retryFixtureUpsert(write, pause = ms => new Promise(resolve => setTimeout(resolve, ms)), log = console.log) {
  const initial = await write();
  if (initial.status !== 544) return initial;
  if (typeof initial.arrayBuffer === "function") await initial.arrayBuffer();
  log("STORAGE_E2E_TRANSIENT HTTP 544 — one retry of identical fixture bytes and JWT");
  await pause(2000);
  return write();
}
function denialIsProof(status, payload, allowHiddenRead = false) {
  if (status === 401 || status === 403) return true;
  if (status === 404 && allowHiddenRead) return /not.?found|does not exist/i.test(String(payload?.error ?? "")+" "+String(payload?.message ?? "")+" "+String(payload?.code ?? ""));
  if (status !== 400) return false;
  return /row.level.security|permission denied|unauthori[sz]ed|access.denied|forbidden|not authorized|insufficient.privilege|invalid.jwt/i.test(String(payload?.error ?? "")+" "+String(payload?.message ?? "")+" "+String(payload?.code ?? ""));
}
module.exports = { retryFixtureUpsert, denialIsProof };
