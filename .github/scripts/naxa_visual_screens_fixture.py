import http.server,json,threading,time
from urllib.parse import urlsplit
office="10000000-0000-4000-8000-000000000001"
product="20000000-0000-4000-8000-000000000001"
user="30000000-0000-4000-8000-000000000001"
favorite=False
lock=threading.Lock()
class Handler(http.server.BaseHTTPRequestHandler):
    def out(self,data,status=200):
        body=json.dumps(data).encode()
        self.send_response(status); self.send_header("Content-Type","application/json");self.send_header("Content-Length",str(len(body)));self.send_header("Connection","close");self.end_headers();self.wfile.write(body)
    def authorized(self):
        return self.headers.get("Authorization") in {"Bearer qa-motion-promoteur","Bearer qa-motion-client","Bearer qa-visual-local-access"}
    def do_GET(self):
        p=urlsplit(self.path).path
        if p=="/health": return self.out({"ok":True})
        if not self.authorized(): return self.out({},403)
        role=self.headers["Authorization"].split("-")[-1]
        if p=="/api/v1/auth/session": return self.out({"profile":{"active":True,"ageVerified":True,"role":role,"activePharmacyId":office},"user":{"id":user}})
        if p=="/rest/v1/pharmacies": return self.out([{"id":office,"nom":"Officine de qualification","ville":"Douala","quartier":"Fixture","actif":True,"livraison_active":False,"rayon_livraison_km":5}])
        if p=="/rest/v1/produits": return self.out([{"id":product,"nom":"Produit de qualification","forme":"Fixture","sur_ordonnance":False}])
        if p=="/rest/v1/favoris_client":
            with lock: return self.out([{"produit_ref":product,"nom":"Produit de qualification"}] if favorite else [])
        return self.out({},404)
    def do_POST(self):
        global favorite
        if not self.authorized(): return self.out({},403)
        p=urlsplit(self.path).path
        args=json.loads(self.rfile.read(int(self.headers.get("Content-Length","0"))) or b"{}")
        if p=="/api/suivi/professionnels/recherche":
            time.sleep(8)
            return self.out({"results":[{"display_name":"Professionnel de test","specialty":"Qualification","city":"Douala","available_now":True}]})
        if p=="/api/medical/specialty-intent":
            if args.get("allow_external_ai") != False: return self.out({},403)
            time.sleep(5)
            return self.out({"source":"local","specialties":["Qualification"]})
        if p=="/rest/v1/rpc/get_universe_public_status": return self.out([{"slug":"parapharmacie","enabled":True}])
        if p=="/rest/v1/rpc/get_universe_catalog_v2": return self.out([{"universe_slug":"parapharmacie","owner_type":"pharmacie","owner_id":office,"product_id":product,"name":"Savon de qualification","partner_name":"Officine de qualification","available_quantity":3,"price_fcfa":1000}])
        if p=="/rest/v1/rpc/naxa_set_pharmacy_delivery_config":
            return self.out({"ok":True}) if args=={"p_pharmacie":office,"p_active":True,"p_rayon_km":5} else self.out({},400)
        if p=="/rest/v1/favoris_client":
            if args.get("user_id")!=user or args.get("produit_ref")!=product: return self.out({},400)
            with lock: favorite=True
            return self.out({})
        return self.out({},404)
    def do_DELETE(self):
        global favorite
        if not self.authorized() or urlsplit(self.path).path!="/rest/v1/favoris_client": return self.out({},403)
        with lock: favorite=False
        return self.out({})
http.server.ThreadingHTTPServer(("127.0.0.1",3000),Handler).serve_forever()
