package in.stillhome.launcher;

import java.io.*;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;

/** Versioned, authenticated password envelope. Only the picker reads or writes the file. */
final class Vault {
    static final int MAGIC=0x53544c31;
    static SecretKeySpec key(char[] password,byte[] salt)throws GeneralSecurityException{
        PBEKeySpec p=new PBEKeySpec(password,salt,600000,256);
        try{
            byte[] bytes=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(p).getEncoded();
            try{return new SecretKeySpec(bytes,"AES");}finally{Arrays.fill(bytes,(byte)0);}
        }finally{p.clearPassword();}
    }
    static byte[] seal(byte[] data,char[] password)throws Exception{
        SecureRandom rng=new SecureRandom();byte[] salt=new byte[16];rng.nextBytes(salt);
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE,key(password,salt));
        byte[] nonce=c.getIV();if(nonce.length!=12)throw new IOException();
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        DataOutputStream out=new DataOutputStream(buf);
        out.writeInt(MAGIC);out.write(salt);out.write(nonce);out.write(c.doFinal(data));return buf.toByteArray();
    }
    static boolean locked(byte[] data)throws IOException{
        return new DataInputStream(new ByteArrayInputStream(data)).readInt()==MAGIC;
    }
    static byte[] open(byte[] data,char[] password)throws Exception{
        if(data.length<48||!locked(data))throw new IOException();
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key(password,Arrays.copyOfRange(data,4,20)),new GCMParameterSpec(128,data,20,12));
        return c.doFinal(data,32,data.length-32);
    }
}
