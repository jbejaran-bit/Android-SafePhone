"""Ephemeral lab mailbox. Bind to loopback behind a TLS reverse proxy only."""
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import re
import time
import hashlib
import sys
import threading

CONNECTION_TIMEOUT = 4
MAX_WORKERS = 16

class MailboxServer(ThreadingHTTPServer):
    request_queue_size = MAX_WORKERS * 2

    # Limit concurrent sockets; an incomplete request must not block other
    # families or spawn an unbounded number of worker threads.
    def __init__(self, address, handler, clock):
        super().__init__(address, handler)
        self.clock, self.data = clock, {}
        self.data_lock = threading.Lock()
        self.workers = threading.BoundedSemaphore(MAX_WORKERS)

    def get_request(self):
        connection, address = super().get_request()
        connection.settimeout(CONNECTION_TIMEOUT)  # includes HTTP headers
        return connection, address

    def process_request(self, request, client_address):
        if not self.workers.acquire(blocking=False):
            self.shutdown_request(request)
            return
        try:
            super().process_request(request, client_address)
        except BaseException:
            self.workers.release()
            raise

    def process_request_thread(self, request, client_address):
        try:
            super().process_request_thread(request, client_address)
        finally:
            self.workers.release()

    def handle_error(self, request, client_address):
        # A disconnected/timed-out client is expected, especially on mobile.
        # Do not log request content; unexpected programming errors still log.
        if not isinstance(sys.exc_info()[1], (ConnectionError, TimeoutError)):
            super().handle_error(request, client_address)

class Handler(BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass

    def process(self, write):
        match = re.fullmatch(r'Bearer ([A-Za-z0-9_-]{43})', self.headers.get("Authorization", ""))
        if not match or self.path not in ("/request", "/answer"):
            return self.send_error(403)
        channel = match[1]
        key = hashlib.sha256(channel.encode()).digest()
        index = 1 if self.path == "/request" else 2
        value = None
        if write:
            length = self.headers.get("Content-Length", "")
            if not re.fullmatch("[0-9]{1,3}",length) or int(length)>256 or self.headers.get("Transfer-Encoding"):
                return self.send_error(413)
            value = self.rfile.read(int(length))
            if len(value)!=int(length):
                return self.send_error(400)
        # Never hold the mailbox lock while reading/writing a socket. Check
        # expiry after the complete body arrives and serialize updates.
        with self.server.data_lock:
            status, body = self.mailbox(channel,key,index,write,value)
        if status != 200:
            return self.send_error(status)
        self.send_response(200)
        self.send_header("Cache-Control", "no-store")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def mailbox(self, channel, key, index, write, value):
        now = self.server.clock()
        data = self.server.data
        for stale in [k for k, v in data.items() if v[0] <= now]:
            del data[stale]
        item = data.get(key)
        if write:
            if index == 1:
                if not re.fullmatch(rb"SP1\."+channel.encode()+rb"\.(OPEN|LOCK)\.[A-Za-z0-9_-]{43}",value):
                    return 400, None
                if key not in data and len(data)>=512:
                    return 503, None
                data[key] = [now+120, value, None]
            else:
                if not item or not value.startswith(item[1]+b".") or not re.fullmatch(rb"[A-Za-z0-9_-]{80,110}",value[len(item[1])+1:]):
                    return 409, None
                item[2] = value
            return 200, b"OK"
        if item and item[index]:
            return 200, item[index]
        return 404, None

    def do_GET(self):
        self.process(False)

    def do_POST(self):
        self.process(True)

def create(port=8090, clock=time.monotonic):
    return MailboxServer(("127.0.0.1",port), Handler, clock)

if __name__ == "__main__":
    with create() as service:
        service.serve_forever()
