package ru.brigada.work;

final class Passwords {
    static final class Error {
        final int field;
        final String message;
        Error(int field,String message){this.field=field;this.message=message;}
    }
    static Error validate(String... s){
        if(s[0]!=null){
            if(s[0].trim().length()<8)return new Error(0,Lang.t("Личный пароль должен содержать минимум 8 символов"));
            if(!s[0].equals(s[1]))return new Error(1,Lang.t("Повторите личный пароль точно как в первом поле"));
        }
        if(s[2]!=null){
            if(s[2].trim().length()<8)return new Error(2,Lang.t("Пароль бригады должен содержать минимум 8 символов"));
            if(s[2].equals(s[0]))return new Error(2,Lang.t("Для бригады придумайте другой пароль. Этот уже выбран для входа"));
            if(s[3]!=null&&!s[2].equals(s[3]))return new Error(3,Lang.t("Повтор пароля бригады не совпадает. Проверьте буквы и пробелы"));
        }
        return null;
    }
}
