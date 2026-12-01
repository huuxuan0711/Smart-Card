package com.example.smartcard

import com.example.smartcard.core.network.HttpTransport
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Local JVM server only; no backend, Android UI or emulator. */
class BackendDownloadTest {
    @Test fun authenticatedDownloadPreservesBinaryBytesWithoutJsonOrTextConversion() = runBlocking {
        val payload=ByteArray(180_000){(it%256).toByte()}
        val server=HttpServer.create(InetSocketAddress("127.0.0.1",0),0)
        var authorization:String?=null
        server.createContext("/artifact"){ exchange->authorization=exchange.requestHeaders.getFirst("Authorization");exchange.sendResponseHeaders(200,payload.size.toLong());exchange.responseBody.use { it.write(payload) } }
        server.start();val file=File.createTempFile("releasepass-download-",".apk")
        try {
            val response=HttpTransport().download("http://127.0.0.1:${server.address.port}","/artifact","session",file,200_000)
            assertEquals(200,response.status);assertEquals("Bearer session",authorization);assertArrayEquals(payload,file.readBytes());assertEquals("",response.body)
        }finally{file.delete();server.stop(0)}
    }
    @Test fun redirectDoesNotForwardCredentialOrDownloadUnreviewedLocation() = runBlocking {
        val server=HttpServer.create(InetSocketAddress("127.0.0.1",0),0);var followed=false
        server.createContext("/artifact"){exchange->exchange.responseHeaders.set("Location","/other");exchange.sendResponseHeaders(302,-1);exchange.close()}
        server.createContext("/other"){exchange->followed=true;exchange.sendResponseHeaders(200,1);exchange.responseBody.use {it.write(1)}}
        server.start();val file=File.createTempFile("releasepass-download-",".apk")
        try{val response=HttpTransport().download("http://127.0.0.1:${server.address.port}","/artifact","session",file,1024);assertEquals(302,response.status);assertFalse(followed);assertEquals(0,file.length())}
        finally{file.delete();server.stop(0)}
    }
    @Test fun knownOversizedDownloadIsRejectedBeforeWritingAndChunkedTransferCannotExceedLimit() = runBlocking {
        val server=HttpServer.create(InetSocketAddress("127.0.0.1",0),0)
        server.createContext("/known"){exchange->exchange.sendResponseHeaders(200,2048);runCatching{exchange.responseBody.use {it.write(ByteArray(2048))}}}
        server.createContext("/chunked"){exchange->exchange.sendResponseHeaders(200,0);runCatching{exchange.responseBody.use {it.write(ByteArray(2048))}}}
        server.start();val file=File.createTempFile("releasepass-download-",".apk")
        try{for(path in listOf("/known","/chunked")){
            file.writeBytes(byteArrayOf())
            try{HttpTransport().download("http://127.0.0.1:${server.address.port}",path,"session",file,1024);fail("Oversized transfer must fail")}catch(_:IllegalStateException){}
            assertTrue(file.length()<=1024)
        }}finally{file.delete();server.stop(0)}
    }
}
