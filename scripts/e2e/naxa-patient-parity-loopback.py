from http.server import BaseHTTPRequestHandler, HTTPServer
from urllib.parse import urlparse, parse_qs
import json
host='127.0.0.1'
user='11111111-1111-4111-8111-111111111111'
other='33333333-3333-4333-8333-333333333333'
thread='22222222-2222-4222-8222-222222222222'
alien='44444444-4444-4444-8444-444444444444'
exam='55555555-5555-4555-8555-555555555555'
data=[dict(id=thread,client_id=user,client_archived_at=None,anonyme=False,pharmacies=dict(nom="Pharmacie fictive")),
      dict(id=alien,client_id=other,client_archived_at=None,anonyme=False)]
msg=[dict(id='m0',corps='Initial Web',expediteur='pharmacie',lu_le=None)]
exams=[dict(id=exam,client_id=user,status='published',title='Résultat fictif',published_at='2026-12-01',exam_result_contents=dict(report_text='Rapport fictif'),exam_result_files=[]),
       dict(id=alien,client_id=other,status='published'),dict(id=thread,client_id=user,status='draft')]
class Handler(BaseHTTPRequestHandler):
 def log_message(self,*args): pass
 def respond(self,status,x):
  self.send_response(status); self.send_header('Content-Type','application/json'); self.end_headers()
  self.wfile.write(json.dumps(x).encode())
 def subject(self):
  return {'Bearer owner':user,'Bearer another':other}.get(self.headers.get('Authorization'))
 def do_GET(self):
  if self.path=='/ready': return self.respond(200,True)
  actor=self.subject()
  if not actor: return self.respond(401,{})
  u=urlparse(self.path); q=parse_qs(u.query)
  if u.path=='/rest/v1/fils_messages':
   rows=[r for r in data if r['client_id']==actor]
   if q.get('client_archived_at')==['is.null']: rows=[r for r in rows if r['client_archived_at'] is None]
   if q.get('client_archived_at')==['not.is.null']: rows=[r for r in rows if r['client_archived_at'] is not None]
  elif u.path=='/rest/v1/messages_pharmacie':
   rows=list(msg) if actor==user and q.get('fil_id')==['eq.'+thread] else []
  elif u.path=='/rest/v1/exam_results':
   rows=[r for r in exams if r['client_id']==actor and r['status']=='published']
  else: return self.respond(404,{})
  for key in ['id','client_id','status']:
   if key in q and q[key][0].startswith('eq.'): rows=[r for r in rows if r.get(key)==q[key][0][3:]]
  if q.get('order',[''])[0].startswith('created_at.desc') and u.path.endswith('messages_pharmacie'): rows.reverse()
  return self.respond(200,rows)
 def do_POST(self):
  x=json.loads(self.rfile.read(int(self.headers.get('Content-Length',0))) or '{}')
  if self.subject()!=user or x.get('p_fil')!=thread: return self.respond(403,{'message':'refus fixture'})
  if self.path.endswith('/repondre_message'):
   msg.append(dict(id='m'+str(len(msg)),expediteur='client',corps=x['p_corps'],lu_le=None))
  elif self.path.endswith('/marquer_fil_lu'): msg[0]['lu_le']='2026-12-19'
  elif self.path.endswith('/archiver_conversation_client'): data[0]['client_archived_at']='2026-12-19' if x['p_archiver'] else None
  else: return self.respond(404,{})
  self.respond(200,True)
HTTPServer((host,8765),Handler).serve_forever()
