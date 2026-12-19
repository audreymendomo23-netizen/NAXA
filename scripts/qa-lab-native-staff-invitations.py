from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
from urllib.parse import urlsplit,parse_qs
import json
u="11111111-1111-4111-8111-111111111111"
site="22222222-2222-4222-8222-222222222222"
inv="33333333-3333-4333-8333-333333333333"
mode=None; withdrawn=False; records=[]; posted=[]; staff_reads=0
class Fixture(BaseHTTPRequestHandler):
 protocol_version="HTTP/1.1"
 def answer(self,v,code=200):
  raw=json.dumps(v).encode(); self.send_response(code); self.send_header("Content-Type","application/json");self.send_header("Content-Length",str(len(raw)));self.end_headers();self.wfile.write(raw)
 def allowed(self):
  return self.headers.get("Authorization")=="Bearer ui-fixture-token"
 def do_GET(self):
  global staff_reads
  if not self.allowed():return self.answer({},403)
  q=urlsplit(self.path);w="partner" if mode=="para" else "pharmacy"
  if q.path=="/api/v1/auth/session":
   role="responsable" if mode=="para" else "promoteur"
   return self.answer({"ok":True,"user":{"id":u},"profile":{"role":role,"activeRole":role,"activeWorkspace":w,"active":True,"ageVerified":True}})
  if q.path=="/api/invitations":
   if parse_qs(q.query)!={"workspace":[w],"establishmentId":[site]}:return self.answer({},403)
   staff_reads+=1
   return self.answer({"canCreate":not withdrawn,"roles":[] if withdrawn else (["caisse"] if mode=="para" else ["preparateur"]),"invitations":records})
  if q.path=="/api/v1/partenaire/affectations":
   return self.answer({"ok":True,"partner_id":site,"rows":[]})
  return self.answer([],200)
 def do_POST(self):
  global mode,withdrawn,records,posted,staff_reads
  try: body=json.loads(self.rfile.read(int(self.headers.get("Content-Length",0))) or "{}")
  except ValueError:return self.answer({},400)
  if self.path.startswith("/lab/reset/"):
   mode=self.path.rsplit("/",1)[1];withdrawn=False;records=[];posted=[];staff_reads=0;return self.answer({})
  if self.path=="/lab/withdraw":
   if mode!="para" or staff_reads!=1:return self.answer({},409)
   withdrawn=True;return self.answer({})
  if self.path.startswith("/lab/check/"):
   checks={"para":withdrawn and staff_reads>=2 and posted==[],"pharmacy":len(posted)==1 and len(records)==1}
   ok=checks[self.path.rsplit("/",1)[1]]
   return self.answer({"ok":ok},200 if ok else 409)
  if not self.allowed():return self.answer({},403)
  if self.path=="/rest/v1/rpc/naxa_active_role_partner":return self.answer(site)
  if self.path=="/rest/v1/rpc/naxa_can_partner":return self.answer(True)
  if self.path=="/api/invitations":
   posted.append(body)
   if withdrawn or mode!="pharmacy" or body!={"kind":"staff","workspace":"pharmacy","establishmentId":site,"email":"pilote@example.invalid","role":"preparateur"}:return self.answer({},403)
   rec={"id":inv,"kind":"staff","workspace":"pharmacy","establishmentId":site,"email":body["email"],"role":body["role"],"status":"pending"}
   records.append(rec);return self.answer({"invitation":rec})
  return self.answer({},404)
ThreadingHTTPServer(("127.0.0.1",8765),Fixture).serve_forever()
