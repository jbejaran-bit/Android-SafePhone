package es.safephone

import java.security.Signature

fun signedResponse(request:String, signer:Signature):String {
    Wire.checkRequest(request)
    signer.update(request.toByteArray())
    return request+"."+Wire.encode(signer.sign())
}
