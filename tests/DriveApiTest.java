package ru.brigada.work;
import java.io.*;
import java.net.*;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.charset.StandardCharsets.ISO_8859_1;
public class DriveApiTest {
    static byte[] stored;
    static int status=200;
    static class Endpoint extends HttpURLConnection {
        ByteArrayOutputStream request=new ByteArrayOutputStream();
        String verb;
        Endpoint(URL u){super(u);}
        public void setRequestMethod(String method){verb=method;}
        public OutputStream getOutputStream(){return request;}
        public void connect(){}
        public void disconnect(){}
        public boolean usingProxy(){return false;}
        public int getResponseCode(){return status;}
        public InputStream getInputStream(){
            assert url.getHost().equals("www.googleapis.com");
            assert getRequestProperty("Authorization").equals("Bearer test");
            byte[] answer="{\"id\":\"file_1\"}".getBytes(UTF_8);
            if(verb.equals("GET")){
                if(url.getQuery().contains("spaces=appDataFolder")){
                    answer=(stored==null?"{\"files\":[]}":"{\"files\":[{\"id\":\"file_1\"}]}").getBytes(UTF_8);
                }else{assert url.getPath().endsWith("/file_1");answer=stored;}
            }else if(verb.equals("POST")){
                String body=new String(request.toByteArray(),ISO_8859_1);
                assert body.contains("appDataFolder")&&body.contains("Trigada-");
                String marker="application/octet-stream\r\n\r\n";
                stored=body.substring(body.indexOf(marker)+marker.length(),body.lastIndexOf("\r\n--")).getBytes(ISO_8859_1);
            }else{
                assert verb.equals("PATCH")&&url.getPath().endsWith("/file_1");stored=request.toByteArray();
            }
            return new ByteArrayInputStream(answer);
        }
    }
    public static void main(String[] args)throws Exception{
        URL.setURLStreamHandlerFactory(s->new URLStreamHandler(){protected URLConnection openConnection(URL u){return new Endpoint(u);}});
        GoogleDisk d=new GoogleDisk("test","team");
        assert d.find()==null;
        byte[] a=Wire.random(5000),b=Wire.random(13000);
        d.write(a);assert Arrays.equals(a,d.find());
        d.write(b);assert Arrays.equals(b,d.find());
        status=403;
        try{d.find();throw new AssertionError();}catch(GoogleDisk.HttpError err){assert err.status==403;}
        System.out.println("OK Drive REST mock: personal appDataFolder, multipart create, binary read, update, 403");
    }
}
