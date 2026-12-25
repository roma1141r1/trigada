package ru.brigada.work;
import java.io.*;
import static ru.brigada.work.Wire.*;

final class Legacy {
    static final String SOURCE="/data/user/0/ru.brigada.work/files/journal2";
    static final String COMMAND="if [ \"$(/system/bin/id -u)\" != 0 ]; then exit 61; fi; "+
        "for f in "+SOURCE+" /data/data/ru.brigada.work/files/journal2; do "+
        "if [ -f \"$f\" ]; then /system/bin/cat \"$f\" || exit 63; exit 0; fi; done; exit 62";
    static class Problem extends IOException {Problem(String msg){super(msg);}}
    static Process start()throws Problem {
        boolean denied=false;
        for(String cmd:new String[]{"/system/bin/su","/system/xbin/su","/sbin/su","su"}){
            try{return new ProcessBuilder(cmd,"-c",COMMAND).start();}
            catch(IOException ex){denied|=String.valueOf(ex.getMessage()).contains("error=13");}
        }
        throw new Problem(denied?Lang.t("R02 · Система запретила запуск su. Проверьте правила Magisk для «Тригада Выезд»."):Lang.t("R01 · Приложение не видит su. Проверьте, не скрыт ли root для ru.brigada.field в Magisk."));
    }
    static byte[] read(InputStream in)throws IOException{
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        byte[] chunk=new byte[16384];int n;
        while((n=in.read(chunk))!=-1){
            if(n>Migration.MAX-buf.size())throw new Problem(Lang.t("J01 · Размер журнала превышает лимит обмена 8 МиБ."));
            buf.write(chunk,0,n);
        }
        return buf.toByteArray();
    }
    static byte[] root()throws Exception{
        Process p=start();
        try(InputStream in=p.getInputStream()){
            p.getOutputStream().close();
            byte[] data=read(in);
            int code=p.waitFor();
            switch(code){
                case 0:return data;
                case 61:throw new Problem(Lang.t("R03 · su запустился без прав root."));
                case 62:throw new Problem(Lang.t("R04 · Root получен. Файл journal2 не найден в основном профиле. Проверьте, открывается ли журнал в 0.25."));
                case 63:throw new Problem(Lang.t("R05 · Root получен, но не удалось прочитать journal2."));
                default:throw new Problem(Lang.t("R06 · su завершился с кодом ")+code+Lang.t(". Проверьте доступ «Тригада Выезд» в Magisk → Суперпользователь."));
            }
        }finally{p.destroy();}
    }
    static Book decodeJournal(byte[] bytes)throws Problem{
        if(bytes.length==0)throw new Problem(Lang.t("J02 · Файл журнала пуст."));
        try{return unpack(bytes);}
        catch(Exception e){throw new Problem(Lang.t("J03 · Не удалось разобрать журнал (")+bytes.length+Lang.t(" байт). Выберите исходный journal2 из 0.25."));}
    }
}
