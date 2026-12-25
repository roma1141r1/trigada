package ru.brigada.work;

class LanguageTest {
    public static void main(String[] args) {
        String trip=Trip.title("125Б","Check valve");
        assert Lang.title(trip).equals(trip);
        assert Lang.t(Shift.label[2]).equals("Кофе-тайм до 10:30");
        Lang.english=true;
        assert Lang.title(trip).equals("Well pad trip №125Б · Check valve");
        assert Trip.title("125Б","Check valve").equals(trip);
        assert Lang.title("Ремонт насоса").equals("Ремонт насоса");
        assert Lang.title(IdleRules.DEFAULT).equals("Work planning");
        assert Lang.t(Shift.label[2]).equals("Coffee break until 10:30");
        assert Rotation.remaining(21).equals("21 days left on rotation");
        assert Rotation.remaining(1).equals("1 day left on rotation");
        assert WorkIcon.icon("Frac pump repair").equals(WorkIcon.icon("Ремонт насоса"));
        assert WorkIcon.icon("PLC programming").equals("💻");
        Lang.english=false;
        assert Lang.t("Начать").equals("Начать");
        assert Lang.title(trip).equals(trip);
        System.out.println("OK: language changes, time, icons and stored titles");
    }
}
