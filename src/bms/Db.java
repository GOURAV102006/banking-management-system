package bms;
import java.nio.file.*;
import java.sql.*;
import java.util.*;

final class Db {
    static final Path home = Path.of(System.getenv().getOrDefault("BMS_DATA","data")).toAbsolutePath();
    static Connection open() throws SQLException {
        Connection c = DriverManager.getConnection("jdbc:sqlite:"+home.resolve("branch.db"));
        try (Statement s=c.createStatement()) { s.execute("pragma foreign_keys=on"); s.execute("pragma busy_timeout=5000"); }
        return c;
    }
    static void upgradeAccountNumbers(Connection c) throws SQLException {
    final long base = 100_000_000_000L;

    // Check account references after both tables have been updated.
    exec(c, "PRAGMA defer_foreign_keys = ON");

    exec(c, "UPDATE accounts SET id = id + ? WHERE id < ?", base, base);
    exec(c, "UPDATE ledger SET account = account + ? WHERE account < ?", base, base);

    // Set the next account number even when the database has no accounts yet.
    exec(c, """
        INSERT INTO sqlite_sequence(name, seq)
        SELECT 'accounts', ?
        WHERE NOT EXISTS (
            SELECT 1 FROM sqlite_sequence WHERE name = 'accounts'
        )
        """, base);

    exec(c, """
        UPDATE sqlite_sequence
        SET seq = MAX(seq, ?, (SELECT COALESCE(MAX(id), 0) FROM accounts))
        WHERE name = 'accounts'
        """, base);
}
    static void init() throws Exception {
        Files.createDirectories(home.resolve("backups"));
        try (Connection c=open()) {
            c.setAutoCommit(false);
            for (String ddl : List.of(
                "create table if not exists customers(id integer primary key, name text not null, address text not null, phone text unique not null, email text collate nocase unique not null)",
                "create table if not exists users(id integer primary key, username text collate nocase unique not null, secret text not null, role text not null check(role in ('Admin','Staff','Customer')), customer integer unique references customers(id))",
                "create table if not exists accounts(id integer primary key autoincrement, customer integer not null references customers(id), kind text not null, balance integer not null check(typeof(balance)='integer' and balance between 0 and 99999999999999), status text not null default 'Active' check(status in ('Active','Closed')))",
                "create table if not exists ledger(id integer primary key, ref text not null, account integer not null references accounts(id), kind text not null, change integer not null, balance integer not null, time text not null)",
                "create index if not exists history on ledger(account,time)",
                "create table if not exists requests(token text primary key)"
            )) exec(c,ddl);
            upgradeAccountNumbers(c);
            String configuredPassword = System.getenv("BMS_ADMIN_PASSWORD");

if (configuredPassword == null || configuredPassword.isBlank()) {
    configuredPassword = UUID.randomUUID().toString().substring(0, 18);
}

if (configuredPassword.length() < 8) {
    throw new IllegalArgumentException("BMS_ADMIN_PASSWORD must contain at least 8 characters.");
}

if (rows(c, "select id from users limit 1").isEmpty()) {
    exec(
        c,
        "insert into users(username,secret,role) values(?,?,?)",
        "admin",
        Inputs.hash(configuredPassword),
        "Admin"
    );
    c.commit();
    System.out.println("Administrator account created for username: admin");
} else {
    exec(
        c,
        "update users set secret=? where username='admin'",
        Inputs.hash(configuredPassword)
    );
    c.commit();
    System.out.println("Administrator password loaded from environment.");
}
        }
    }
    static PreparedStatement prepare(Connection c,String sql,Object... args) throws SQLException {
        PreparedStatement p=c.prepareStatement(sql);
        for(int i=0;i<args.length;i++) p.setObject(i+1,args[i]);
        return p;
    }
    static int exec(Connection c,String sql,Object... args) throws SQLException {
        try(var p=prepare(c,sql,args)){return p.executeUpdate();}
    }
    static List<Map<String,String>> rows(Connection c,String sql,Object... args) throws SQLException {
        var out=new ArrayList<Map<String,String>>();
        try(var p=prepare(c,sql,args); var r=p.executeQuery()){
            while(r.next()){
                var row=new LinkedHashMap<String,String>();
                for(int i=1;i<=r.getMetaData().getColumnCount();i++) row.put(r.getMetaData().getColumnLabel(i),r.getString(i));
                out.add(row);
            }
        }
        return out;
    }
    static Map<String,String> one(Connection c,String sql,Object... args) throws SQLException{
        var list=rows(c,sql,args);
        if(list.isEmpty()) throw new IllegalArgumentException("Record not found.");
        return list.get(0);
    }
}
