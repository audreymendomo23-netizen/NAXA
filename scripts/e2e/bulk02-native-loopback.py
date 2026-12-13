"""Synthetic test-only HTTP peer, no upstream calls and no credentials."""
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse, parse_qs
import json, re, threading

ORDER = "11111111-1111-4111-8111-111111111111"
MISSION = "22222222-2222-4222-8222-222222222222"
PHARMACY = "33333333-3333-4333-8333-333333333333"
PRODUCT = "44444444-4444-4444-8444-444444444444"
CLIENT = "55555555-5555-4555-8555-555555555555"
CREDIT = "66666666-6666-4666-8666-666666666666"
PROOF = b"%PDF-1.7\nBULK02 synthetic file\n%%EOF\n"
uploaded = set()
submitted = set()
checks = set()
lock = threading.Lock()

class Handler(BaseHTTPRequestHandler):
    # Explicit framing prevents reuse of a socket closed by the synthetic peer.
    protocol_version = "HTTP/1.1"
    def log_message(self, *args):
        pass
    def send(self, status, payload):
        body = json.dumps(payload).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Connection", "close")
        self.close_connection = True
        self.end_headers()
        self.wfile.write(body)
    def verify(self, condition, label):
        if not condition:
            raise ValueError(label)
        with lock:
            checks.add(label)
    def handle_request(self):
        u = urlparse(self.path)
        p = u.path
        if p == "/health":
            return self.send(200, {"ready": True})
        if p == "/results":
            return self.send(200, sorted(checks))
        token = self.headers.get("Authorization")
        if token == "Bearer bulk02-denied-token":
            self.verify(p == "/api/pay/" + ORDER, "invalid_bearer_denied")
            return self.send(401, {"error": "fixture denial"})
        self.verify(token in ("Bearer bulk02-lab-token", "Bearer bulk02-false-token"), "bearer_header")
        if p.startswith("/rest/v1/") or p.startswith("/storage/v1/"):
            self.verify(self.headers.get("apikey") == "bulk02-lab-anon", "anon_header")
        else:
            self.verify(self.headers.get("apikey") is None, "no_anon_on_web")
        self.verify(self.headers.get("Cache-Control") == "no-store", "no_store")
        raw = self.rfile.read(int(self.headers.get("Content-Length", "0")))
        if p.startswith("/storage/v1/object/credit-marketplace-justificatifs/"):
            proof_path = p.split("/credit-marketplace-justificatifs/", 1)[1]
            self.verify(self.command == "POST" and self.headers.get("Content-Type") == "application/pdf" and self.headers.get("x-upsert") == "false", "private_proof_upload_contract")
            self.verify(raw == PROOF and re.fullmatch(CLIENT + r"/[0-9a-f-]{36}\.pdf", proof_path) is not None, "actual_file_bytes")
            with lock:
                uploaded.add(proof_path)
            return self.send(200, {"Key": proof_path})
        data = json.loads(raw) if raw else {}
        if p == "/rest/v1/rpc/naxa_client_set_delivery_payment_mode":
            self.verify(data == {"p_reservation": ORDER, "p_mode": "mtn_marchand"}, "payment_mode_payload")
            return self.send(200, True)
        if p == "/api/pay/" + ORDER:
            self.verify(self.command == "GET", "payment_read")
            return self.send(200, {"total": 2500, "merchant_code": "123456"})
        if p == "/api/client/paiements/livraison/confirmation/" + ORDER:
            self.verify(self.command == "GET", "confirmation_read")
            return self.send(200, {"status": "not_submitted"})
        if p == "/api/client/paiements/livraison/share":
            if data.get("smsText"):
                self.verify(data == {"reservationId": ORDER, "canal": "mtn_momo", "smsText": "BULK02 synthetic SMS only"}, "voluntary_sms_payload")
                return self.send(202, {"received": True, "status": "awaiting_merchant_sms"})
            self.verify(data.get("reservationId") == ORDER and data.get("canal") == "mtn_momo" and data.get("amount") == 2500 and data.get("smsText") == "" and data.get("fieldSources", {}).get("amount") == "manual_entry", "manual_declaration_payload")
            return self.send(202, {"received": True, "status": "manual_review"})
        if p == "/rest/v1/rpc/naxa_delivery_tracking":
            self.verify(data == {"p_reservation": ORDER}, "tracking_payload")
            return self.send(200, {"mission_id": MISSION, "events": [{"event_type": "location", "latitude": 4.05, "longitude": 9.7}]})
        if p == "/rest/v1/rpc/naxa_delivery_confirm_received":
            self.verify(data.get("p_mission") == MISSION, "receipt_mission")
            if token == "Bearer bulk02-false-token":
                self.verify(data.get("p_note") is None, "false_ack_fixture")
                return self.send(200, False)
            self.verify(data.get("p_note") == "x"*300, "receipt_note_limit")
            return self.send(200, True)
        if p == "/rest/v1/rpc/naxa_patient_credit_submit_once":
            proof_path = data.get("p_justificatif_path")
            self.verify(data.get("p_pharmacie") == PHARMACY and proof_path in uploaded, "credit_uses_uploaded_proof")
            if data.get("p_items") is None:
                self.verify(proof_path in submitted and data.get("p_telephone") is None and data.get("p_date_remboursement") is None, "credit_recovery")
            else:
                self.verify(data.get("p_items") == [{"produit_id": PRODUCT, "quantite": 1}], "credit_items")
                with lock:
                    submitted.add(proof_path)
            return self.send(200, CREDIT)
        if p in ("/rest/v1/client_credit_requests", "/rest/v1/client_credits", "/rest/v1/client_credit_operations"):
            self.verify(parse_qs(u.query).get("client_id") == ["eq." + CLIENT], "history_scoped_" + p.rsplit("/",1)[1])
            return self.send(200, [{"id": CREDIT}] if p.endswith("_requests") else [])
        raise ValueError("unexpected route")
    def dispatch(self):
        try:
            self.handle_request()
        except (ValueError, KeyError, TypeError) as e:
            self.send(400, {"error": str(e)})
    do_GET = dispatch
    do_POST = dispatch

ThreadingHTTPServer(("127.0.0.1", 8765), Handler).serve_forever()
