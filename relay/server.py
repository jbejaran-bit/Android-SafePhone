"""Ephemeral lab mailbox. Bind to loopback behind a TLS reverse proxy only."""
from http.server import BaseHTTPRequestHandler, HTTPServer
import re
import time
import hashlib

class Handler(BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass

    def process(self, write):
        self.connection.settimeout(4)
        match = re.fullmatch(r'Bearer ([A-Za-z0-9_-]{43})', self.headers.get("Authorization", ""))
        if not match or self.path not in ("/request", "/answer"):
            return self.send_error(403)
        channel = match[1]
        key = hashlib.sha256(channel.encode()).digest()
        now = self.server.clock()
        data = self.server.data
        for stale in [k for k, v in data.items() if v[0] <= now]:
            del data[stale]
        item = data.get(key)
        index = 1 if self.path == "/request" else 2
        if write:
            length = self.headers.get("Content-Length", "")
            if not re.fullmatch("[0-9]{1,3}",length) or int(length)>256 or self.headers.get("Transfer-Encoding"):
                return self.send_error(413)
            value = self.rfile.read(int(length))
            if len(value)!=int(length):
                return self.send_error(400)
            if index == 1:
                if not re.fullmatch(rb"SP1\."+channel.encode()+rb"\.(OPEN|LOCK)\.[A-Za-z0-9_-]{43}",value):
                    return self.send_error(400)
                if key not in data and len(data)>=512:
                    return self.send_error(503)
                data[key] = [now+120, value, None]
            else:
                if not item or not value.startswith(item[1]+b".") or not re.fullmatch(rb"[A-Za-z0-9_-]{80,110}",value[len(item[1])+1:]):
                    return self.send_error(409)
                item[2] = value
            body = b"OK"
        elif item and item[index]:
            body = item[index]
        else:
            return self.send_error(404)
        self.send_response(200)
        self.send_header("Cache-Control", "no-store")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        self.process(False)

    def do_POST(self):
        self.process(True)

def create(port=8090, clock=time.monotonic):
    httpd = HTTPServer(("127.0.0.1",port), Handler)
    httpd.clock, httpd.data = clock, {}
    return httpd

if __name__ == "__main__":
    with create() as service:
        service.serve_forever()
