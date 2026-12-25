package ru.brigada.work;

import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static ru.brigada.work.Wire.*;

final class GoogleDisk {
    static final String API="https://www.googleapis.com/drive/v3/files";
    static final String UPLOAD="https://www.googleapis.com/upload/drive/v3/files";
    static final String SCOPE="https://www.googleapis.com/auth/drive.appdata";
    static class HttpError extends IOException {
        final int status;
        HttpError(int code){status=code;}
    }
    final String token,name;
    String id;
    GoogleDisk(String token,String key){
        this.token=token;name="Trigada-"+Identity.enc(hash(key))+".bin";
    }
    byte[] request(String address,String method,String type,byte[] data)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(address).openConnection();
        try{
            c.setInstanceFollowRedirects(false);c.setUseCaches(false);
            c.setConnectTimeout(15000);c.setReadTimeout(40000);
            c.setRequestMethod(method);
            c.setRequestProperty("Authorization","Bearer "+token);
            if(data!=null){
                c.setDoOutput(true);c.setFixedLengthStreamingMode(data.length);
                c.setRequestProperty("Content-Type",type);
                try(OutputStream out=c.getOutputStream()){out.write(data);}
            }
            int status=c.getResponseCode();
            if(status<200||status>=300)throw new HttpError(status);
            return CloudData.read(c.getInputStream());
        }finally{c.disconnect();}
    }
    JSONObject json(byte[] data)throws Exception{return new JSONObject(new String(data,UTF_8));}
    String fileId(JSONObject file)throws Exception{
        String value=file.getString("id");check(value.matches("[a-zA-Z0-9_-]+"));return value;
    }
    byte[] find()throws Exception{
        String query=URLEncoder.encode("trashed = false and name = '"+name+"'","UTF-8");
        JSONObject response=json(request(API+"?spaces=appDataFolder&fields=nextPageToken,files(id)&pageSize=2&q="+query,"GET",null,null));
        JSONArray files=response.getJSONArray("files");
        check(files.length()<=1&&!response.has("nextPageToken"));
        if(files.length()==0)return null;
        id=fileId(files.getJSONObject(0));return read();
    }
    byte[] read()throws Exception{return request(API+"/"+id+"?alt=media","GET",null,null);}
    void write(byte[] data)throws Exception{
        if(id==null){
            String boundary="t"+code();
            JSONObject meta=new JSONObject().put("name",name).put("parents",new JSONArray().put("appDataFolder"));
            ByteArrayOutputStream body=new ByteArrayOutputStream();
            body.write(("--"+boundary+"\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n"+meta+"\r\n--"+boundary+"\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes(UTF_8));
            body.write(data);body.write(("\r\n--"+boundary+"--\r\n").getBytes(UTF_8));
            id=fileId(json(request(UPLOAD+"?uploadType=multipart&fields=id","POST","multipart/related; boundary="+boundary,body.toByteArray())));
        }else request(UPLOAD+"/"+id+"?uploadType=media","PATCH","application/octet-stream",data);
        check(Arrays.equals(data,read()));
    }
}
