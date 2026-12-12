package es.safephone

import java.net.URL
import javax.net.ssl.HttpsURLConnection

object Relay {
    fun valid(server:String) = server.matches(Regex("https://[a-zA-Z0-9.-]{1,160}(:[0-9]{1,5})?"))
    fun exchange(server:String,id:String,kind:String,body:String?):String {
        require(valid(server) && Wire.validId(id) && kind in listOf("request","answer"))
        val connection = URL("$server/$kind").openConnection() as HttpsURLConnection
        return try {
            connection.connectTimeout=5000
            connection.readTimeout=5000
            connection.instanceFollowRedirects=false
            connection.useCaches=false
            connection.setRequestProperty("Authorization","Bearer $id")
            if (body!=null) {
                connection.doOutput=true
                connection.outputStream.use { it.write(body.toByteArray()) }
            }
            check(connection.responseCode==200)
            connection.inputStream.bufferedReader().use {
                val buf=CharArray(257)
                val out=StringBuilder()
                while(true) {
                    val n=it.read(buf)
                    if(n<0) break
                    require(out.length+n<=256)
                    out.append(buf,0,n)
                }
                out.toString()
            }
        } finally { connection.disconnect() }
    }
}
