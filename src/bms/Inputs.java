package bms;
import java.util.*;
import java.math.*;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.*;

final class Inputs {
    static String field(Map<String,String> f,String key,int max){
        String s=f.getOrDefault(key,"").strip();
        if(s.isEmpty()||s.length()>max) throw new IllegalArgumentException("Check the "+key+" field.");
        return s;
    }
    static String choice(String s,String... choices){
        if(!Arrays.asList(choices).contains(s)) throw new IllegalArgumentException("Choose a valid option.");
        return s;
    }
    static long money(String s,boolean zero){
        if(s==null||!s.matches("[0-9]{1,12}(\\.[0-9]{1,2})?")) throw new IllegalArgumentException("Enter an amount with up to 12 digits and two decimal places.");
        long n=new BigDecimal(s).movePointRight(2).longValueExact();
        if(n==0&&!zero)throw new IllegalArgumentException("Amount must be greater than zero.");
        return n;
    }
    static byte[] derive(String pw,byte[] salt)throws Exception{
        var spec=new PBEKeySpec(pw.toCharArray(),salt,210000,256);
        try{return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}finally{spec.clearPassword();}
    }
    static String hash(String pw)throws Exception {
        byte[] salt=new byte[16]; new SecureRandom().nextBytes(salt);
        var enc=Base64.getEncoder();
        return enc.encodeToString(salt)+"."+enc.encodeToString(derive(pw,salt));
    }
    static boolean verifies(String pw,String hash)throws Exception{
        String[] parts=hash.split("\\.");var dec=Base64.getDecoder();
        return MessageDigest.isEqual(dec.decode(parts[1]),derive(pw,dec.decode(parts[0])));
    }
    static String esc(String s){return s==null?"":s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");}
}
