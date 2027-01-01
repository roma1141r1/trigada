package ru.brigada.work;
import java.util.*;
import static ru.brigada.work.Wire.*;

final class WorkIcon {
    // Match word stems, prioritizing the equipment over a general verb.
    private static final String[][] rules={
        {"📅","планер","planning","briefing","meeting","планирован","планерк","планерка","наряд","инструктаж","совещан","пятиминут","план:"},
        {"🙈","slacking","проебыва","проеб:"},
        {"🍽️","lunch","breakfast","dinner","обед","завтрак","ужин","перекус","столовая"},
        {"😴","resting","sleeping","отдыха","отдых:","сплю:","сон:"},
        {"☕","coffee","tea:","кофе:","кофей","чаепит","чай:"},
        {"🔋","battery","charging","аккумулятор","акб:","батаре","зарядк"},
        {"⚡","electric","wiring","generator","cable","relay","inverter","электрик","электро","проводк","кабел","разъем","питани","автомат:","контактор","предохранител","генератор","дгу:","дэс:","частотник","кз:","инвертор","реле:"},
        {"💻","software","firmware","controller","laptop","programming","плк:","plc:","siemens:","программ","прошив","контроллер","ноутбук","компьютер","софт:","scada:","hmi:","панел","плат:","платы:","плату:","пайк","паяю"},
        {"📡","network","radio","antenna","связ","антенн","радио","сети:","сеть:","ethernet:","profibus:","модем","интернет","рация:","рации:","рацию:","камер"},
        {"🌡️","sensor","gauge","calibration","pressure","temperature","датчик","метран","термопар","манометр","кип:","кипиа:","калибров","давлен","температур"},
        {"🔥","heater","weld","свар","варю:","горелк","отопител","вебаст","webasto","подогрев","планар"},
        {"🔧","pump","engine","diesel","motor","valve","hydraulic","compressor","hose","насос","помп","гидравлик","клапан","компрессор","двигател","дизел","мотор","редуктор","шланг","рукав","тормоз","форсунк","фильтр"},
        {"⛽","fuel","заправ","гсм:","топлив","соляр"},
        {"🚛","truck","mercedes","actros","vehicle","trip","камаз","мерседес","актрос","машин","авто:","транспорт","выезд","дорог","переезд","доставк","рейс:","еду:","вахтовк"},
        {"🏗️","crane","loading","кран:","краном:","погруз","разгруз","такелаж","строп"},
        {"🛢️","well:","frac:","oil:","грп:","скважин","куст:","кусте:","флот:","нефт","закачк","гидроразрыв"},
        {"🔍","diagnos","inspect","test","check","проверк","проверя","поиск","диагност","осмотр","замер","испытан","тестир","ревизи"},
        {"🧰","repair","replac","maintenance","install","ремонт","почин","чиню:","замен","меняю:","монтаж","демонтаж","сборк","разборк","обслужив","то:","ппр:","наладк","настройк"},
        {"📋","report","document","отчет","заявк","документ","журнал","бумаг","таблиц","ведомост","сдача","приемка","заполн"},
        {"📦","inventory","tool","склад","запчаст","зип:","инвентар","инструмент"},
        {"🧹","clean","wash","уборк","убира","чистк","очистк","мойк","мою:","снег"},
        {"⏳","wait","ожидан","ожида","жду:","простой:"}
    };
    static String icon(String title){
        if(Trip.isTrip(title))return "🚙";
        String[] words=title.toLowerCase(Locale.ROOT).replace('ё','е').split("[^а-яa-z0-9]+");
        for(String[] rule:rules)for(int i=1;i<rule.length;i++){
            String key=rule[i];
            for(String w:words)if(key.endsWith(":")?key.length()==w.length()+1&&key.startsWith(w):w.startsWith(key))return rule[0];
        }
        return "💼";
    }
    static String label(Job j){return icon(j.title)+"  "+Lang.title(j.title);}
    static String badge(Person p,long now){
        boolean pending=false;
        for(Job j:p.jobs){
            if(j.end!=0)continue;
            pending=true;
            if(j.paused(now))continue;
            return icon(j.title);
        }
        return pending?"⏸️":"🟢";
    }
}
