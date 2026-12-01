package bms;
import com.sun.net.httpserver.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import static bms.Inputs.*;

public final class Main {
    static final Map<String,Session> sessions=new HashMap<>();
    static final class Session {
        String user,csrf=UUID.randomUUID().toString(),notice="";
        long seen=System.currentTimeMillis();
    }
    static Map<String,String> parse(String s){
        var f=new HashMap<String,String>();
        if(s!=null)for(String kv:s.split("&")){
            String[] v=kv.split("=",2);
            if(v.length==2)f.put(URLDecoder.decode(v[0],StandardCharsets.UTF_8),URLDecoder.decode(v[1],StandardCharsets.UTF_8));
        }
        return f;
    }
    static void send(HttpExchange e,int code,String type,byte[] b)throws Exception{
        e.getResponseHeaders().set("Content-Type",type);
        e.sendResponseHeaders(code,b.length);e.getResponseBody().write(b);
    }
    static void html(HttpExchange e,int code,String body)throws Exception{send(e,code,"text/html; charset=utf-8",body.getBytes(StandardCharsets.UTF_8));}
    static void redirect(HttpExchange e,String page)throws Exception{e.getResponseHeaders().set("Location","/?page="+page);e.sendResponseHeaders(303,-1);}
    static Session fresh(HttpExchange e){
        String key=UUID.randomUUID().toString();var s=new Session();sessions.put(key,s);
        e.getResponseHeaders().set("Set-Cookie","bms="+key+"; Path=/; HttpOnly; SameSite=Strict");return s;
    }
    static String landing(Map<String,String> f){
        return switch(f.get("op")){
            case "customer","editCustomer"->"customers";case "open","close","editAccount"->"accounts";
            case "Deposit","Withdrawal","Transfer"->"teller";case "backup","staff","customerLogin"->"admin";case "register"->"login";default->"home";};
    }
    static void serve(HttpExchange e){
        try {
            var h=e.getResponseHeaders();h.set("Cache-Control","no-store");h.set("X-Content-Type-Options","nosniff");
            h.set("Content-Security-Policy","default-src 'self'; frame-ancestors 'none'; form-action 'self'; base-uri 'none'");
            String path=e.getRequestURI().getPath();
            if(path.equals("/style.css")||path.equals("/ui.js")){
                send(e,200,path.endsWith("css")?"text/css":"text/javascript",Files.readAllBytes(Path.of("web",path.substring(1))));return;
            }
            boolean action=path.equals("/action");
            if(!action&&!path.equals("/")){html(e,404,"Page not found");return;}
            if(!e.getRequestMethod().equals(action?"POST":"GET")){html(e,405,"Method unavailable");return;}
            long now=System.currentTimeMillis();sessions.values().removeIf(s->now-s.seen>1800000);
            String key="";
            for(String cookie:e.getRequestHeaders().getOrDefault("Cookie",List.of()))for(String kv:cookie.split(";"))if(kv.trim().startsWith("bms="))key=kv.trim().substring(4);
            Session s=sessions.get(key);if(s==null)s=fresh(e);s.seen=now;
            try(Connection c=Db.open()){
                Map<String,String> u=s.user==null?Map.of():Db.one(c,"select id,username,role,customer from users where id=?",s.user);
                if(!action){
                    var q=parse(e.getRequestURI().getRawQuery());String msg=s.notice;s.notice="";
                    html(e,200,u.isEmpty()?Pages.auth("register".equals(q.get("page")),s.csrf,msg):Pages.render(c,u,q,s.csrf,msg));return;
                }
                byte[] bytes=e.getRequestBody().readNBytes(16385);
                if(bytes.length>16384)throw new IllegalArgumentException("Form too large.");
                var f=parse(new String(bytes,StandardCharsets.UTF_8));
                if(!s.csrf.equals(f.get("csrf")))throw new SecurityException("Session expired. Reopen the form.");
                String op=field(f,"op",30);
                if(op.equals("login")){
                    var found=Db.rows(c,"select id,secret from users where username=?",field(f,"username",40));
                    if(found.isEmpty()||!verifies(f.getOrDefault("password",""),found.get(0).get("secret")))throw new IllegalArgumentException("Invalid username or password.");
                    sessions.remove(key);s=fresh(e);s.user=found.get(0).get("id");redirect(e,"home");return;
                }
                if(op.equals("logout")){sessions.remove(key);fresh(e);redirect(e,"login");return;}
                if(u.isEmpty()&&!op.equals("register"))throw new SecurityException("Sign in to continue.");
                String msg;
                if(op.equals("backup")||op.equals("restore")){
                    Bank.admin(u);
                    if(op.equals("backup"))msg="Backup created: "+Bank.backup(c).getFileName();
                    else{Bank.restore(c,f.get("file"));sessions.clear();s=fresh(e);msg="Database restored. Sign in again.";}
                }else{
                    c.setAutoCommit(false);
                    String token=UUID.fromString(field(f,"token",36)).toString();
                    if(Db.exec(c,"insert or ignore into requests values(?)",token)==0)throw new IllegalArgumentException("This form was already submitted.");
                    msg=Bank.operate(c,u,f);c.commit();
                }
                s.notice="<p class=notice role=status>"+esc(msg)+"</p>";redirect(e,landing(f));
            }
        }catch(Exception ex){
            int status=ex instanceof SecurityException?403:ex instanceof IllegalArgumentException?400:500;
            String message=status==500?"Database or storage operation failed. Check available disk space and permissions.":ex.getMessage();
            if(ex instanceof SQLException&&ex.getMessage().contains("UNIQUE constraint failed")){
                status=409;message="A record with that username, phone number or email already exists.";
            }
            if(status==500)System.err.println(ex);
            try{html(e,status,Pages.head("Request unsuccessful")+"<main class=error><small>BRANCHLINE</small><h1>Request unsuccessful</h1><p role=alert>"+esc(message)+"</p><button id=back>Return to form</button><p><a href='/'>Open workspace</a></p></main></body></html>");}catch(Exception ignored){}
        }finally{e.close();}
    }
    public static void main(String[] args)throws Exception{
        Db.init();int port=Integer.parseInt(System.getenv().getOrDefault("BMS_PORT","8080"));
        String host = System.getenv().getOrDefault("BMS_HOST", "127.0.0.1");
        var server = HttpServer.create(new InetSocketAddress(host, port), 32);
        server.createContext("/",Main::serve);server.setExecutor(Executors.newSingleThreadExecutor());server.start();
        System.out.println("Open http://127.0.0.1:"+port+" in your browser. Press Ctrl+C to stop.");
    }
}
