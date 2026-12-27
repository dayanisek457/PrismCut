package studio.prismcut;
import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;

final class AgentKey {
    static final String ALIAS="PrismCut.Gemini.v1";
    static KeyStore store()throws Exception{
        KeyStore s=KeyStore.getInstance("AndroidKeyStore");s.load(null);return s;
    }
    static void save(SharedPreferences prefs,String raw)throws Exception{save(prefs,raw,ALIAS);}
    static void save(SharedPreferences prefs,String raw,String ALIAS)throws Exception{
        KeyStore s=store();
        if(!s.containsAlias(ALIAS)){
            KeyGenerator gen=KeyGenerator.getInstance("AES","AndroidKeyStore");
            gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            gen.generateKey();
        }
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,s.getKey(ALIAS,null));
        prefs.edit().putString("iv",Base64.encodeToString(c.getIV(),Base64.NO_WRAP))
            .putString("secret",Base64.encodeToString(c.doFinal(raw.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP)).apply();
    }
    static String read(SharedPreferences prefs)throws Exception{return read(prefs,ALIAS);}
    static String read(SharedPreferences prefs,String ALIAS)throws Exception{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,store().getKey(ALIAS,null),new GCMParameterSpec(128,Base64.decode(prefs.getString("iv",""),Base64.DEFAULT)));
        return new String(c.doFinal(Base64.decode(prefs.getString("secret",""),Base64.DEFAULT)),StandardCharsets.UTF_8);
    }
    static void forget(SharedPreferences prefs){forget(prefs,ALIAS);}
    static void forget(SharedPreferences prefs,String ALIAS){
        prefs.edit().remove("secret").remove("iv").apply();
        try{store().deleteEntry(ALIAS);}catch(Exception ignored){}
    }
}
