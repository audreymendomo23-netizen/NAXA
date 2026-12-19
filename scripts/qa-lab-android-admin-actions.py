from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlsplit, parse_qs
import json
u="11111111-1111-4111-8111-111111111111"
partner="22222222-2222-4222-8222-222222222222"
names=["parapharmacie","bebe-maman","examens","suivi","prestations"]
seen=[]
values={}
checked={}
class Fixture(BaseHTTPRequestHandler):
 protocol_version = 'HTTP/1.1'
 def answer(self, value, code=200):
  data=json.dumps(value).encode()
  self.send_response(code); self.send_header("Content-Type","application/json");self.send_header("Content-Length",str(len(data)));self.end_headers();self.wfile.write(data)
 def do_GET(self):
  uri=urlsplit(self.path); q=parse_qs(uri.query)
  if uri.path.startswith("/lab/check/"):
   mode=uri.path.rsplit("/",1)[1]
   match=(seen==["open:parapharmacie","open:bebe-maman"] and values["parapharmacie"] and not values["bebe-maman"]) if mode=="universe" else seen==["position","position"]
   return self.answer({"ok":match},200 if match else 409)
  if self.headers.get("Authorization")!="Bearer ui-fixture-token": return self.answer({},403)
  if uri.path=="/api/v1/auth/session": return self.answer({"ok":True,"user":{"id":u},"profile":{"role":"admin","activeRole":"admin","activeWorkspace":"admin","active":True,"ageVerified":True}})
  if uri.path=="/rest/v1/universes":
   k=q["slug"][0][3:];return self.answer([{"slug":k,"enabled":values.get(k,False)}])
  if uri.path=="/rest/v1/feature_flags":
   k=q["flag_key"][0][3:];return self.answer([{"flag_key":k,"enabled":values.get(k.removeprefix("universe."),False)}])
  return self.answer({},404)
 def do_POST(self):
  try: body=json.loads(self.rfile.read(int(self.headers.get("Content-Length",0))) or "{}")
  except ValueError: return self.answer({},400)
  if self.path.startswith("/lab/reset/"):
   seen.clear()
   values.update({name:False for name in names})
   return self.answer({"ok":True})
  if self.headers.get("Authorization")!="Bearer ui-fixture-token": return self.answer({},403)
  if self.path=="/rest/v1/rpc/get_universe_public_status": return self.answer([{"slug":name,"enabled":values[name]} for name in names])
  if self.path=="/rest/v1/rpc/naxa_business_function": return self.answer("admin")
  if self.path=="/rest/v1/rpc/admin_set_universe_enabled":
   slug=body.get("p_slug"); enabled=body.get("p_enabled")
   if slug not in names or enabled is not True: return self.answer({},400)
   seen.append("open:"+slug)
   if slug=="bebe-maman": return self.answer({"message":"synthetic refusal"},403)
   values[slug]=enabled
   return self.answer(None)
  if self.path=="/api/v1/admin/partner-position":
   if body!={"partner_id":partner,"latitude":"4.05","longitude":"9.7"}: return self.answer({"ok":False},400)
   seen.append("position")
   return self.answer({"ok":False},403) if len(seen)==1 else self.answer({"ok":True,"partner_id":partner})
  return self.answer({},404)

ThreadingHTTPServer(("127.0.0.1",8765),Fixture).serve_forever()
