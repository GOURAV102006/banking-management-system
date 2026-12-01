package bms;
import java.sql.*;
import java.util.*;
import java.time.*;
import java.nio.file.*;
import java.math.*;
import static bms.Inputs.*;
import static bms.Db.*;

final class Pages {
    static String cash(Object n){return "₹"+String.format(Locale.US,"%,.2f",new BigDecimal(n.toString()).movePointLeft(2));}
    static String input(String label,String key,String type,String value){
        String extra=switch(key){case "amount"->" min='0' step='.01'";case "phone"->" pattern='[0-9]{10}' maxlength='10'";case "password"->" maxlength='128'";default->"";};
        return "<label>"+label+"<input required name='"+key+"' type='"+type+"' value='"+esc(value)+"'"+extra+"></label>";
    }
    static String fld(String l,String k){return input(l,k,"text","");}
    static String hidden(String k,String v){return "<input type=hidden name='"+k+"' value='"+esc(v)+"'>";}
    static String opts(String... v){String s="";for(String x:v)s+="<option>"+esc(x)+"</option>";return s;}
    static String select(String label,String name,String options){return "<label>"+label+"<select required name='"+name+"'>"+options+"</select></label>";}
    static String btn(String label){return "<button>"+label+"</button>";}
    static String form(String op,String csrf,String fields,String label){
        return "<form method=post action='/action'>"+hidden("csrf",csrf)+hidden("token",UUID.randomUUID().toString())+hidden("op",op)+fields+btn(label)+"</form>";
    }
    static String card(String title,String body){return "<section><h2>"+title+"</h2>"+body+"</section>";}
    static String profile(Map<String,String> r){
        return input("Full name","name","text",r.get("name"))+input("Address","address","text",r.get("address"))+input("Contact number","phone","tel",r.get("phone"))+input("Email","email","email",r.get("email"));
    }
    static String loginFields(){return fld("Username","username")+input("Password","password","password","");}
    static String head(String title){return "<!doctype html><html lang=en><meta charset=utf-8><meta name=viewport content='width=device-width, initial-scale=1'><title>"+title+" · Branchline BMS</title><link rel=stylesheet href='/style.css'><script defer src='/ui.js'></script><body>";}
    static String brand(){return "<div class=brand><b class=mark>Ⅲ</b> Branchline</div>";}
    static String auth(boolean reg,String csrf,String msg){
        return head(reg?"Register":"Sign in")+"<main class=auth><div class=identity>"+brand()+"<div class=arch></div><small>BANKING MANAGEMENT SYSTEM</small><h1>Branch workspace</h1></div><section><h1>"+(reg?"Create customer login":"Welcome back")+"</h1>"+msg+form(reg?"register":"login",csrf,(reg?profile(Map.of()):"")+loginFields(),reg?"Register":"Sign in")+"<p><a href='/?page="+(reg?"login":"register")+"'>"+(reg?"Back to sign in":"Register as a customer")+"</a></p></section></main></body></html>";
    }
    static String table(String[] headers,List<String[]> rows){
        StringBuilder b=new StringBuilder("<div class=scroll><table><thead><tr>");
        for(String h:headers)b.append("<th>").append(h).append("</th>");
        b.append("</tr></thead><tbody>");
        if(rows.isEmpty())b.append("<tr><td colspan='"+headers.length+"' class=empty>No records to display.</td></tr>");
        for(var row:rows){b.append("<tr>");for(String v:row)b.append("<td>").append(v).append("</td>");b.append("</tr>");}
        return b.append("</tbody></table></div>").toString();
    }
    static String link(String page,String t){return "<a href='/?page="+page+"'>"+t+"</a>";}
    static String optionList(List<Map<String,String>> list,String label){
        StringBuilder b=new StringBuilder("<option value=''>Select…</option>");
        for(var r:list)b.append("<option value='"+r.get("id")+"'>"+r.get("id")+" · "+esc(r.get(label))+"</option>");
        return b.toString();
    }
    static String render(Connection c,Map<String,String> u,Map<String,String> q,String csrf,String msg)throws Exception{
        boolean staff=!"Customer".equals(u.get("role")),admin="Admin".equals(u.get("role"));
        var nav=new LinkedHashMap<String,String>();nav.put("home","Overview");nav.put("customers",staff?"Customers":"My profile");nav.put("accounts","Accounts");
        if(staff)nav.put("teller","Teller desk");nav.put("history","Statements");if(admin)nav.put("admin","Administration");
        String page=q.getOrDefault("page","home");
        if(!nav.containsKey(page))throw new SecurityException("You do not have access to this page.");
        String title=nav.get(page);
        var customers=staff?rows(c,"select * from customers order by name"):rows(c,"select * from customers where id=?",u.get("customer"));
        String sql="select a.*,c.name from accounts a join customers c on a.customer=c.id";
        var accounts=staff?rows(c,sql+" order by a.id desc"):rows(c,sql+" where c.id=? order by a.id desc",u.get("customer"));
        var active=accounts.stream().filter(r->r.get("status").equals("Active")).toList();
        String accountOptions=optionList(active,"name"), customerOptions=optionList(customers,"name");
        StringBuilder b=new StringBuilder(head(title)+"<aside>"+brand()+"<small>BANKING WORKSPACE</small><nav>");
        for(var n:nav.entrySet())b.append("<a class='"+(page.equals(n.getKey())?"on":"")+"' href='/?page="+n.getKey()+"'>"+n.getValue()+"</a>");
        b.append("</nav><footer><strong>"+esc(u.get("username"))+"</strong><span>"+u.get("role")+"</span>"+form("logout",csrf,"","Sign out")+"</footer></aside><main class=workspace><header>Branch workspace <span>/</span> "+title+"</header><h1>"+title+"</h1>"+msg);
        switch(page){
            case "home" -> {
                BigDecimal total=accounts.stream().map(r->new BigDecimal(r.get("balance"))).reduce(BigDecimal.ZERO,BigDecimal::add);
                b.append("<div class=metrics><article class=hero><small>AVAILABLE BALANCE · INR</small><strong>"+cash(total)+"</strong></article><article><small>ACTIVE ACCOUNTS</small><strong>"+active.size()+"</strong></article><article><small>"+(staff?"CUSTOMERS":"CLOSED ACCOUNTS")+"</small><strong>"+(staff?customers.size():accounts.size()-active.size())+"</strong></article></div>");
                b.append(card("Quick actions","<div class=actions>"+(staff?link("customers#new","＋ Add customer")+link("accounts#new","＋ Open account")+link("teller","⇄ Move money"):"")+link("history","View statements →")+"</div>"));
                b.append(card("Recent activity",historyTable(history(c,u,Map.of(),8))));
            }
            case "customers" -> {
                var data=new ArrayList<String[]>();
                for(var r:customers)data.add(new String[]{"C"+r.get("id"),esc(r.get("name")),esc(r.get("address")),esc(r.get("phone")),esc(r.get("email")),staff?link("customers&amp;edit="+r.get("id")+"#new","Edit"):""});
                b.append(card(staff?"Customer directory":"Contact details",table(new String[]{"ID","Name","Address","Phone","Email",""},data)));
                if(staff){
                    String id=q.get("edit");
                    var r=id==null?Map.<String,String>of():one(c,"select * from customers where id=?",id);
                    b.append("<div id=new>"+card(id==null?"Add customer":"Edit customer C"+esc(id),form(id==null?"customer":"editCustomer",csrf,hidden("id",id)+profile(r),"Save customer"))+"</div>");
                }
            }
            case "accounts" -> {
                b.append(card("Balance enquiry","<form method=get>"+hidden("page","accounts")+fld("Account number","lookup")+btn("Check balance")+"</form>"));
                if(q.containsKey("lookup")){
                    var found=Bank.account(c,field(q,"lookup",20),u);
                    b.append(card("Account "+esc(found.get("id")), "<p>"+esc(found.get("kind"))+" · "+esc(found.get("status"))+"</p><strong>"+cash(found.get("balance"))+"</strong>"));
                }
                var data=new ArrayList<String[]>();
                for(var r:accounts)data.add(new String[]{r.get("id"),esc(r.get("name")),r.get("kind"),cash(r.get("balance")),"<i>"+r.get("status")+"</i>",link("history&amp;id="+r.get("id"),"Statement")+(staff&&r.get("status").equals("Active")?" · "+link("accounts&amp;edit="+r.get("id")+"#new","Manage"):"")});
                b.append(card("Account balances",table(new String[]{"Number","Customer","Type","Available balance","Status",""},data)));
                if(staff){
                    String id=q.get("edit");
                    if(id==null)b.append("<div id=new>"+card("Open account",form("open",csrf,select("Customer","customer",customerOptions)+select("Account type","kind",opts("Savings","Current"))+input("Initial deposit (₹)","amount","number","0.00"),"Open account"))+"</div>");
                    else{
                        var a=Bank.account(c,id,u);
                        b.append("<div id=new>"+card("Manage account "+esc(a.get("id")),form("editAccount",csrf,hidden("id",id)+select("Account type","kind",opts(a.get("kind"),a.get("kind").equals("Savings")?"Current":"Savings")),"Update type")+form("close",csrf,hidden("id",id), "Close zero-balance account"))+"</div>");
                    }
                }
            }
            case "teller" -> {
                b.append("<div class=operations>");
                for(String op:List.of("Deposit","Withdrawal","Transfer")){
                    String fields=select(op.equals("Transfer")?"Sender account":"Account","id",accountOptions);
                    if(op.equals("Transfer"))fields+=select("Receiver account","receiver",accountOptions);
                    b.append(card(op,form(op,csrf,fields+input("Amount (₹)","amount","number",""),"Confirm "+op.toLowerCase())));
                }b.append("</div>");
            }
            case "history" -> {
                String id=q.getOrDefault("id",""),kind=q.getOrDefault("kind","");
                StringBuilder options=new StringBuilder("<option value=''>All accounts</option>");
                for(var r:accounts)options.append("<option "+(id.equals(r.get("id"))?"selected":"")+" value='"+r.get("id")+"'>"+r.get("id")+" · "+esc(r.get("name"))+"</option>");
                String types="<option value=''>All types</option>";
                for(String t:List.of("Opening deposit","Deposit","Withdrawal","Transfer in","Transfer out"))types+="<option "+(kind.equals(t)?"selected":"")+">"+t+"</option>";
                b.append(card("Statement filters","<form method=get>"+hidden("page","history")+select("Account","id",options.toString()).replace("<select required","<select")+select("Transaction type","kind",types).replace("<select required","<select")+"<label>From<input type=date name=from value='"+esc(q.get("from"))+"'></label><label>Through<input type=date name=to value='"+esc(q.get("to"))+"'></label>"+btn("Apply filters")+"</form>"));
                b.append(card("Account statement","<p>"+(id.isEmpty()?"All accessible accounts":"Account "+esc(id))+" · "+esc(kind.isEmpty()?"All types":kind)+" · "+esc(q.getOrDefault("from",""))+" — "+esc(q.getOrDefault("to",""))+"</p><button type=button id=print>Print / save PDF</button>"+historyTable(history(c,u,q,0))));
            }
            case "admin" -> {
                b.append(card("Staff access",form("staff",csrf,loginFields(),"Create staff login")));
                b.append(card("Link login to existing customer",form("customerLogin",csrf,select("Customer","customer",optionList(rows(c,"select id,name from customers where id not in (select customer from users where customer is not null) order by name"),"name"))+loginFields(),"Create customer login")));
                try(var paths=Files.list(home.resolve("backups"))){
                    var files=paths.map(p->p.getFileName().toString()).filter(n->n.matches("branch-[0-9T.:-]+\\.db")).sorted(Comparator.reverseOrder()).toArray(String[]::new);
                    b.append(card("Backup &amp; recovery",form("backup",csrf,"","Create database backup")+(files.length==0?"<p>No backups created yet.</p>":"<p>Restoring replaces current records, saves a safety copy, and signs everyone out.</p>"+form("restore",csrf,select("Recovery point","file",opts(files)),"Restore selected backup"))));
                }
            }
        }
        return b.append("</main></body></html>").toString();
    }
    static List<Map<String,String>> history(Connection c,Map<String,String> u,Map<String,String> q,int limit)throws Exception{
        String sql="select l.*,c.name from ledger l join accounts a on a.id=l.account join customers c on c.id=a.customer where 1=1";
        var args=new ArrayList<Object>();
        if(u.get("role").equals("Customer")){sql+=" and c.id=?";args.add(u.get("customer"));}
        String id=q.getOrDefault("id",""),kind=q.getOrDefault("kind","");
        if(!id.isEmpty()){Bank.account(c,id,u);sql+=" and l.account=?";args.add(id);}
        if(!kind.isEmpty()){sql+=" and l.kind=?";args.add(choice(kind,"Opening deposit","Deposit","Withdrawal","Transfer in","Transfer out"));}
        String from=q.getOrDefault("from",""),to=q.getOrDefault("to","");
        try{
            if(!from.isEmpty()){sql+=" and l.time>=?";args.add(LocalDate.parse(from).toString());}
            if(!to.isEmpty()){sql+=" and l.time<?";args.add(LocalDate.parse(to).plusDays(1).toString());}
        }catch(DateTimeException e){throw new IllegalArgumentException("Enter a valid calendar date.");}
        if(!from.isEmpty()&&!to.isEmpty()&&from.compareTo(to)>0)throw new IllegalArgumentException("Start date must precede the end date.");
        return rows(c,sql+" order by l.id desc"+(limit>0?" limit "+limit:""),args.toArray());
    }
    static String historyTable(List<Map<String,String>> logs){
        var r=new ArrayList<String[]>();
        for(var l:logs)r.add(new String[]{esc(l.get("time").replace("T"," ")),l.get("account")+" · "+esc(l.get("name")),esc(l.get("kind")),cash(l.get("change")),cash(l.get("balance")),"<code title='"+esc(l.get("ref"))+"'>"+esc(l.get("ref").substring(0,8))+"</code>"});
        return table(new String[]{"Date &amp; time","Account","Transaction","Amount","Balance after","Reference"},r);
    }
}
