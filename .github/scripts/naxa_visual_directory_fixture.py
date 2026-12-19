import http.server, json, time

class Handler(http.server.BaseHTTPRequestHandler):
    def reply(self, value, code=200):
        body = json.dumps(value).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)
    def do_GET(self):
        if self.path == "/health":
            return self.reply({"ok": True})
        if self.path == "/api/v1/auth/session" and self.headers.get("Authorization") == "Bearer qa-visual-local-access":
            return self.reply({"profile":{"active":True,"ageVerified":True,"role":"patient"},"user":{"id":"qa-visual-user"}})
        return self.reply({}, 404)
    def do_POST(self):
        if self.headers.get("Authorization") != "Bearer qa-visual-local-access":
            return self.reply({}, 403)
        body = self.rfile.read(int(self.headers.get("Content-Length","0")))
        if self.path == "/api/suivi/professionnels/recherche":
            time.sleep(6)
            return self.reply({"results":[{"display_name":"Professionnel de test","specialty":"Qualification","city":"Douala","available_now":True}]})
        if self.path == "/api/medical/specialty-intent":
            if json.loads(body).get("allow_external_ai") != False:
                return self.reply({}, 403)
            time.sleep(4)
            return self.reply({"source":"local","specialties":["Qualification"]})
        return self.reply({}, 404)

http.server.ThreadingHTTPServer(("127.0.0.1", 3000), Handler).serve_forever()
