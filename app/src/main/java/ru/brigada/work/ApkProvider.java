package ru.brigada.work;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

public class ApkProvider extends ContentProvider {
    static final String MIME="application/vnd.android.package-archive";
    static final Uri READY=Uri.parse("content://ru.brigada.field.updates/upgrade.apk");
    static final Uri OWN=Uri.parse("content://ru.brigada.field.updates/Trigada.apk");
    public boolean onCreate(){return true;}
    File file(Uri u){
        if(READY.equals(u))return Updates.ready(getContext());
        if(OWN.equals(u))return new File(getContext().getApplicationInfo().sourceDir);
        throw new IllegalArgumentException();
    }
    public String getType(Uri uri){file(uri);return MIME;}
    public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
        if(!"r".equals(mode))throw new FileNotFoundException();
        return ParcelFileDescriptor.open(file(uri),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    public Cursor query(Uri uri,String[] cols,String s,String[] args,String order){
        File f=file(uri);
        if(cols==null)cols=new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
        MatrixCursor cursor=new MatrixCursor(cols);MatrixCursor.RowBuilder builder=cursor.newRow();
        for(String col:cols){
            if(OpenableColumns.DISPLAY_NAME.equals(col))builder.add("Trigada.apk");
            else if(OpenableColumns.SIZE.equals(col))builder.add(f.length());
            else builder.add(null);
        }
        return cursor;
    }
    public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
    public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
}
