package ru.brigada.work;
import java.util.List;
final class VoiceTitle {
    static String pick(List<String> results){
        if(results==null)return "";
        for(String s:results){
            if(s==null)continue;
            String text=s.replaceAll("[\\s\\p{Z}]+"," ").trim();
            if(text.isEmpty())continue;
            if(text.length()>160){
                int limit=Character.isHighSurrogate(text.charAt(159))?159:160;
                text=text.substring(0,limit).trim();
            }
            return text;
        }
        return "";
    }
}
