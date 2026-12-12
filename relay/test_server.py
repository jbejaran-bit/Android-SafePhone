import http.client
import threading
import unittest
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
        c.request("GET" if body is None else "POST","/"+path,body,
                  {"Authorization":"Bearer "+(token or self.id)})
        r=c.getresponse()
        result=(r.status,r.read().decode())
        c.close()
        return result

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
