package ru.brigada.work;
import java.time.*;
import java.util.*;
import static ru.brigada.work.Wire.*;
import static ru.brigada.work.WorkIcon.*;
class IconTest {
    public static void main(String[] args)throws Exception{
        String[][] examples={{"Ремонт насоса ГРП","🔧"},{"ПЛК Siemens","💻"},{"Замена разъёма","⚡"},
            {"Проверка датчика давления","🌡️"},{"Обед","🍽️"},{"Пью кофе","☕"},{"Проёбываюсь","🙈"},
            {"Планирование рабочего времени","📅"},{"Отдыхаю","😴"},{"Сварка","🔥"},{"Отчёт","📋"},
            {"КАМАЗ","🚛"},{"Новая задача","💼"},{"Webasto","🔥"},{"АКБ","🔋"}};
        for(String[] e:examples)assert icon(e[0]).equals(e[1]):e[0];
        Person p=new Person(UUID.randomUUID().toString(),"Роман",1,1);
        long now=Shift.at(Rotation.FIRST,540,ZoneId.of("UTC"));
        assert badge(p,now).equals("🟢");
        p.start("Ремонт насоса",now);p.active().zone="UTC";
        p.start("Замена АКБ",now);p.active().zone="UTC";
        assert badge(p,now).equals("🔋");
        p.active().setManual(true,now,false);
        assert badge(p,now).equals("🔧");
        p.editJob(1,now,"Проверка кабеля",Collections.emptyMap(),now);
        assert badge(p,now).equals("⚡");
        p.finish(1,now);
        assert badge(p,now).equals("⏸️");
        p.finish(2,now);
        assert badge(p,now).equals("🟢");
        System.out.println("OK: 15 titles, parallel, paused, renamed and completed jobs");
    }
}
