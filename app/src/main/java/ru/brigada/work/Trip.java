package ru.brigada.work;
import java.util.regex.Pattern;
final class Trip {
    static final String LABEL="Выезд на кустовую площадку";
    private static final Pattern NUMBER=Pattern.compile("[0-9][а-яА-ЯёЁa-zA-Z0-9]*(?:[-./][а-яА-ЯёЁa-zA-Z0-9]+)*");
    static boolean valid(String s){
        return s.length()<=20&&NUMBER.matcher(s).matches();
    }
    static String title(String number,String details){
        String n=number.trim(),d=details.trim();
        if(!valid(n))throw new IllegalArgumentException();
        return LABEL+" №"+n+(d.isEmpty()?"":" · "+d);
    }
    static boolean isTrip(String title){
        return title.regionMatches(true,0,LABEL,0,LABEL.length());
    }
}
