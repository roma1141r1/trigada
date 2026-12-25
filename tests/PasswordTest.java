package ru.brigada.work;
class PasswordTest {
    static void expect(int index,String... fields){
        Passwords.Error e=Passwords.validate(fields);
        assert (e==null?-1:e.field)==index;
    }
    public static void main(String[] args){
        String a="личный-123",b="бригада-456";
        expect(-1,a,a,b,b);expect(0,"123","123",b,b);expect(1,a,b,b,b);
        expect(2,a,a,a,a);expect(2,a,a,"123","123");expect(3,a,a,b,b+" ");
        expect(-1,a,a,null,null);expect(-1,null,null,b,b);
        expect(3,null,null,b,a);expect(-1,null,null,b,null);
        System.out.println("OK: password fields, length, equality, mismatch, single and double resets");
    }
}
