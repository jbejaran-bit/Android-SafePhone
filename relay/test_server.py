import http.client
import socket
import threading
import unittest
from concurrent.futures import ThreadPoolExecutor
from server import create

class Exchange(unittest.TestCase):
    def setUp(self):
        self.now=0
        self.server=create(0,lambda:self.now)
        threading.Thread(target=self.server.serve_forever,args=(0.01,),daemon=True).start()
        self.addCleanup(self.server.server_close)
        self.addCleanup(self.server.shutdown)
        self.id="a"*43
        self.q="SP1."+self.id+".OPEN."+"b"*43

    def call(self,path="request",body=None,token=None):
        c=http.client.HTTPConnection(*self.server.server_address,timeout=2)
        try:
            c.request("GET" if body is None else "POST","/"+path,body,
                      {"Authorization":"Bearer "+(token or self.id)})
            r=c.getresponse()
            return (r.status,r.read().decode())
        finally:
            c.close()

    def test_roundtrip(self):
        self.assertEqual(self.call(body=self.q),(200,"OK"))
        self.assertEqual(self.call(),(200,self.q))
        answer=self.q+"."+"A"*96
        self.assertEqual(self.call("answer",answer),(200,"OK"))
        self.assertEqual(self.call("answer"),(200,answer))

    def test_isolation(self):
        self.call(body=self.q)
        self.assertEqual(self.call(token="z"*43)[0],404)
        self.assertEqual(self.call(token="bad")[0],403)

    def test_expiry(self):
        self.call(body=self.q)
        self.now=120
        self.assertEqual(self.call()[0],404)

    def test_bad_inputs(self):
        self.assertEqual(self.call(body="x"*257)[0],413)
        self.assertEqual(self.call(body=self.q.replace("OPEN","RESET"))[0],400)
        self.assertEqual(self.call("answer",self.q+"."+"A"*96)[0],409)

    def test_replacement(self):
        self.call(body=self.q)
        self.call("answer",self.q+"."+"A"*96)
        self.call(body=self.q.replace("OPEN","LOCK"))
        self.assertEqual(self.call("answer")[0],404)
        self.assertEqual(self.call("answer",self.q+"."+"A"*96)[0],409)

    def test_incomplete_headers_do_not_block_other_families(self):
        # A connection that never finishes sending its headers must not
        # monopolize the relay. The other family's request has a 2s timeout.
        with socket.create_connection(self.server.server_address,timeout=2) as stalled:
            stalled.sendall(b"GET /request HTTP/1.1\r\nAuthorization: Bearer ")
            self.assertEqual(self.call(body=self.q),(200,"OK"))
            self.assertEqual(self.call(),(200,self.q))

    def test_incomplete_body_does_not_block_other_families(self):
        with socket.create_connection(self.server.server_address,timeout=2) as stalled:
            stalled.sendall(("POST /request HTTP/1.1\r\nAuthorization: Bearer "+self.id+
                             "\r\nContent-Length: 100\r\n\r\nSP1.").encode())
            other="z"*43
            request="SP1."+other+".OPEN."+"b"*43
            self.assertEqual(self.call(body=request,token=other),(200,"OK"))
            self.assertEqual(self.call(token=other),(200,request))

    def test_answer_does_not_extend_challenge_expiry(self):
        self.assertEqual(self.call(body=self.q),(200,"OK"))
        self.now=119
        self.assertEqual(self.call("answer",self.q+"."+"A"*96),(200,"OK"))
        self.now=120
        self.assertEqual(self.call("answer")[0],404)
        self.assertEqual(self.call("answer",self.q+"."+"A"*96)[0],409)

    def test_concurrent_families_stay_isolated(self):
        def exchange_family(i):
            token=chr(ord("a")+i)*43
            request="SP1."+token+".OPEN."+"b"*43
            answer=request+"."+"A"*96
            self.assertEqual(self.call(body=request,token=token),(200,"OK"))
            self.assertEqual(self.call(token=token),(200,request))
            self.assertEqual(self.call("answer",answer,token),(200,"OK"))
            self.assertEqual(self.call("answer",token=token),(200,answer))
        with ThreadPoolExecutor(max_workers=8) as clients:
            list(clients.map(exchange_family,range(8)))
