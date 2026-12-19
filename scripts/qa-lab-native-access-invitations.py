from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlsplit,parse_qs
import json
u="11111111-1111-4111-8111-111111111111"
p="22222222-2222-4222-8222-222222222222"
inv="33333333-3333-4333-8333-333333333333"
seen=[]
mode=""
class Fixture(BaseHTTPRequestHandler):
 protocol_version="HTTP/1.1"
 def answer(self,v,code=200):
  data=json.dumps(v).encode()
  self.send_response(code);self.send_header("Content-Type","application/json");self.send_header("Content-Length",str(len(data)));self.end_headers();self.wfile.write(data)
 def do_GET(self):
  q=urlsplit(self.path)
  if q.path.startswith("/lab/check/"):
   stage=q.path.rsplit("/",1)[1]
   expected={"before":[],"accept":["accept","accept"],"whatsapp":["whatsapp"]}[stage]
   return self.answer({"ok":seen==expected},200 if seen==expected else 409)
  if self.headers.get("Authorization")!="Bearer ui-fixture-token":return self.answer({},403)
  if q.path=="/api/v1/auth/session":
   role="admin" if mode=="whatsapp" else "client"
   return self.answer({"ok":True,"user":{"id":u},"profile":{"role":role,"activeRole":role,"activeWorkspace":role,"active":True,"ageVerified":True}})
  if q.path=="/api/invitations":
   if parse_qs(q.query)!={"workspace":["partner"],"establishmentId":[p]}: return self.answer({},403)
   return self.answer({"canCreate":False,"roles":[],"invitations":[{"id":inv,"kind":"holder","workspace":"partner","establishmentId":p,"email":"pilote@example.invalid","status":"pending"}]})
  return self.answer([],200)
 def do_POST(self):
  global mode
  try:body=json.loads(self.rfile.read(int(self.headers.get("Content-Length",0))) or "{}")
  except ValueError:return self.answer({},400)
  if self.path.startswith("/lab/reset/"):
   mode=self.path.rsplit("/",1)[1];seen.clear();return self.answer({"ok":True})
  if self.headers.get("Authorization")!="Bearer ui-fixture-token":return self.answer({},403)
  if self.path=="/api/invitations/accept" and mode=="accept" and body=={"token":"4a"*32}:
   seen.append("accept")
   return self.answer({"error":"not_allowed"},403) if len(seen)==1 else self.answer({"accepted":True,"workspace":"partner","establishmentId":p})
  if self.path=="/api/invitations/"+inv+"/whatsapp" and mode=="whatsapp" and body=={}:
   seen.append("whatsapp")
   return self.answer({"whatsappUrl":"https://wa.me/237612345678?text=Invitation%20fictive","maskedPhone":"••• 678"})
  return self.answer({},404)
ThreadingHTTPServer(("127.0.0.1",8765),Fixture).serve_forever()
