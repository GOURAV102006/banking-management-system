package bms;
import java.sql.*;
import java.util.*;
import java.time.*;
import java.nio.file.*;
import static bms.Db.*;
import static bms.Inputs.*;

final class Bank {
    static void staff(Map<String,String> u){if("Customer".equals(u.get("role")))throw new SecurityException("Branch staff access required.");}
    static void admin(Map<String,String> u){if(!"Admin".equals(u.get("role")))throw new SecurityException("Administrator access required.");}
    static String customer(Connection c,Map<String,String> f,boolean edit)throws Exception{
        String name=field(f,"name",90),address=field(f,"address",250),phone=field(f,"phone",10),email=field(f,"email",150);
        if(!phone.matches("[0-9]{10}")||!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))throw new IllegalArgumentException("Enter a 10-digit phone number and a valid email.");
        if(edit){
            if(exec(c,"update customers set name=?,address=?,phone=?,email=? where id=?",name,address,phone,email,f.get("id"))!=1)throw new IllegalArgumentException("Customer not found.");
            return f.get("id");
        }
        exec(c,"insert into customers(name,address,phone,email) values(?,?,?,?)",name,address,phone,email);
        return one(c,"select last_insert_rowid() id").get("id");
    }
    static void user(Connection c,Map<String,String> f,String role,String customer)throws Exception{
        String un=field(f,"username",40),pw=f.getOrDefault("password","");
        if(!un.matches("[a-zA-Z0-9_.-]{3,40}")||pw.length()<8||pw.length()>128)throw new IllegalArgumentException("Use a 3–40 character username and an 8–128 character password.");
        exec(c,"insert into users(username,secret,role,customer) values(?,?,?,?)",un,hash(pw),role,customer);
    }
    static Map<String,String> account(Connection c,String id,Map<String,String> u)throws Exception{
        if("Customer".equals(u.get("role")))return one(c,"select * from accounts where id=? and customer=?",id,u.get("customer"));
        return one(c,"select * from accounts where id=?",id);
    }
    static void post(Connection c,String id,long change,String kind,String ref)throws Exception{
        var a=one(c,"select * from accounts where id=?",id);
        if(!a.get("status").equals("Active"))throw new IllegalArgumentException("This account is closed.");
        long next=Long.parseLong(a.get("balance"))+change;
        if(next<0)throw new IllegalArgumentException("Insufficient available balance.");
        if(next>99999999999999L)throw new IllegalArgumentException("Account balance limit exceeded.");
        exec(c,"update accounts set balance=? where id=?",next,id);
        exec(c,"insert into ledger(ref,account,kind,change,balance,time) values(?,?,?,?,?,?)",ref,id,kind,change,next,LocalDateTime.now().withNano(0).toString());
    }
    static String operate(Connection c,Map<String,String> u,Map<String,String> f)throws Exception{
        String op=f.get("op"),id=f.get("id"),ref=UUID.randomUUID().toString(),kind=f.get("kind");
        if("register".equals(op)){user(c,f,"Customer",customer(c,f,false));return "Registration complete. Sign in to view your profile.";}
        staff(u);
        switch(op){
            case "customer","editCustomer" -> {String cid=customer(c,f,op.equals("editCustomer"));return "Customer C"+cid+" saved.";}
            case "customerLogin" -> {admin(u);String cid=one(c,"select id from customers where id=?",f.get("customer")).get("id");user(c,f,"Customer",cid);return "Customer login linked to C"+cid+"."; }
            case "staff" -> {admin(u);user(c,f,"Staff",null);return "Staff access created.";}
            case "open" -> {
                one(c,"select id from customers where id=?",f.get("customer"));
                long amount=money(f.get("amount"),true);
                exec(c,"insert into accounts(customer,kind,balance) values(?,?,0)",f.get("customer"),choice(kind,"Savings","Current"));
                id=one(c,"select last_insert_rowid() id").get("id");
                if(amount>0)post(c,id,amount,"Opening deposit",ref);
                return "Account "+id+" opened. Balance "+Pages.cash(amount)+".";
            }
            case "editAccount","close" -> {
                var a=account(c,id,u);
                if(!a.get("status").equals("Active"))throw new IllegalArgumentException("Account is already closed.");
                if(op.equals("close")){
                    if(!a.get("balance").equals("0"))throw new IllegalArgumentException("Withdraw or transfer the remaining balance before closing.");
                    exec(c,"update accounts set status='Closed' where id=?",id);
                }else exec(c,"update accounts set kind=? where id=?",choice(kind,"Savings","Current"),id);
                return "Account "+id+" updated.";
            }
            case "Deposit","Withdrawal","Transfer" -> {
                long amount=money(f.get("amount"),false);
                post(c,id,op.equals("Deposit")?amount:-amount,op.equals("Transfer")?"Transfer out":op,ref);
                String msg="Account "+id+" balance "+Pages.cash(account(c,id,u).get("balance"));
                if(op.equals("Transfer")){
                    String dest=one(c,"select id from accounts where id=?",f.get("receiver")).get("id");
                    if(dest.equals(account(c,id,u).get("id")))throw new IllegalArgumentException("Choose two different accounts.");
                    post(c,dest,amount,"Transfer in",ref);
                    msg+=" · Account "+dest+" balance "+Pages.cash(account(c,dest,u).get("balance"));
                }
                return op+" complete. "+msg+" · Ref "+ref;
            }
            default -> throw new IllegalArgumentException("Unknown operation.");
        }
    }
    static Path backup(Connection c)throws Exception{
        Path p=home.resolve("backups").resolve("branch-"+LocalDateTime.now().toString().replace(':','-')+".db");
        exec(c,"vacuum into ?",p.toString());return p;
    }
    static void restore(Connection c,String file)throws Exception{
        if(file==null||!file.matches("branch-[0-9T.:-]+\\.db")||!Files.isRegularFile(home.resolve("backups").resolve(file)))throw new IllegalArgumentException("Select an existing backup.");
        backup(c);
        exec(c,"attach database ? as snap",home.resolve("backups").resolve(file).toString());
        if(!one(c,"pragma snap.integrity_check").containsValue("ok"))throw new IllegalArgumentException("Backup integrity check failed.");
        c.setAutoCommit(false);
        for(String t:List.of("requests","ledger","accounts","users","customers"))exec(c,"delete from "+t);
        for(String t:List.of("customers","users","accounts","ledger","requests"))exec(c,"insert into "+t+" select * from snap."+t);
        Db.upgradeAccountNumbers(c);
        c.commit();
    }
}
