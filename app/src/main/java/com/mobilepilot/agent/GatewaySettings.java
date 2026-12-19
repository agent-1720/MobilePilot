package com.mobilepilot.agent;

import android.content.*;
import android.os.PersistableBundle;
import android.security.keystore.*;
import android.util.Base64;
import android.view.*;
import android.widget.*;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;
import okhttp3.Call;

/** A generated device credential can be reused only with the origin it was paired with. */
final class GatewaySettings extends LinearLayout {
    final MainActivity host;
    final EditText site,secret;
    final CheckBox live,video;
    final TextView status;
    final SharedPreferences storage;
    private static final String ALIAS="pilot-pair-v5";
    private Call probe;
    private String bound="";
    GatewaySettings(MainActivity host){
        super(host);this.host=host;setOrientation(VERTICAL);
        storage=host.getSharedPreferences("pilot5",Context.MODE_PRIVATE);
        site=new EditText(host);site.setHint("https://your-site.netlify.app");site.setSingleLine();
        site.setInputType(17);site.setSaveEnabled(false);addView(site);
        secret=new EditText(host);secret.setHint("Phone token · never your OpenAI key");
        secret.setInputType(129);secret.setSingleLine();secret.setSaveEnabled(false);
        secret.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);addView(secret);
        LinearLayout row=new LinearLayout(host);row.setOrientation(HORIZONTAL);addView(row);
        action(row,"Create & copy token",this::generate);
        action(row,"Test connection",this::check);
        status=new TextView(host);status.setTextSize(14);status.setTextColor(0xff164b5b);addView(status);
        status.setText("Create a token first. Set MOBILEPILOT_TOKEN and OPENAI_API_KEY on your server. Test saves this pairing on this phone.");
        live=new CheckBox(host);live.setText("GPT-Live voice · billed while connected");live.setChecked(true);addView(live);
        video=new CheckBox(host);video.setText("Also share task images with GPT-Live");addView(video);
        live.setOnCheckedChangeListener((x,on)->{video.setEnabled(on);if(!on)video.setChecked(false);});
        action(this,"Forget pairing on this phone",this::forget);
        load();
    }
    void action(LinearLayout box,String name,Runnable work){
        Button b=new Button(host);b.setAllCaps(false);b.setText(name);b.setTextSize(13);
        b.setOnClickListener(v->work.run());box.addView(b,new LayoutParams(0,LayoutParams.WRAP_CONTENT,1));
        if(box==this)b.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
    }
    String url(){return OpenAIClient.origin(site.getText().toString());}
    String token(){return secret.getText().toString().trim();}
    boolean valid(){
        if(url().isEmpty()){host.toast("Use the root HTTPS address of your own gateway");return false;}
        if(!OpenAIClient.token(token())){host.toast("Create a phone token. Keep the API key on the server.");return false;}
        if(!bound.isEmpty()&&!bound.equals(url())){host.toast("Forget the old pairing before changing servers");return false;}
        return true;
    }
    void generate(){
        if(!bound.isEmpty()){host.toast("Forget this pairing before rotating the phone token");return;}
        cancel();
        byte[] bytes=new byte[32];new SecureRandom().nextBytes(bytes);
        String value=Base64.encodeToString(bytes,Base64.NO_WRAP|Base64.URL_SAFE|Base64.NO_PADDING);
        secret.setText(value);
        ClipData clip=ClipData.newPlainText("MobilePilot device token",value);
        PersistableBundle flags=new PersistableBundle();flags.putBoolean("android.content.extra.IS_SENSITIVE",true);
        clip.getDescription().setExtras(flags);
        host.getSystemService(ClipboardManager.class).setPrimaryClip(clip);
        status.setText("Copied. Paste only into MOBILEPILOT_TOKEN on your server. Test the connection after deployment.");
        // Keep this one-time setup usable while the user switches to the hosting dashboard.
        try{save("",value);}catch(Exception e){status.append(" Keep MobilePilot open until paired.");}
    }
    void check(){
        if(!valid())return;
        cancel();
        String origin=url(),credential=token();
        status.setText("Checking gateway and available models…");
        OpenAIClient api=new OpenAIClient(OpenAIClient.http(),host.ui,origin,credential);
        probe=api.post("check",new org.json.JSONObject(),(json,error,retry)->{
            if(!origin.equals(url())||!credential.equals(token())||host.isDestroyed())return;
            if(json==null){status.setText(error+(retry>0?" · retry in "+retry+"s":""));return;}
            if(json.optInt("version")!=5){status.setText("Check the gateway version and address");return;}
            try{save(origin,credential);bound=origin;status.setText("Paired on this phone. ");}
            catch(Exception e){status.setText("Connected for this session. ");}
            status.append("Model list · Terra "+shown(json.optBoolean("fast"))+" · Astra "+shown(json.optBoolean("deep"))+" · Live "+shown(json.optBoolean("live")));
        });
    }
    String shown(boolean listed){return listed?"listed":"unlisted";}
    void cancel(){if(probe!=null)probe.cancel();probe=null;}
    private SecretKey key() throws Exception {
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");store.load(null);
        if(store.containsAlias(ALIAS))return (SecretKey)store.getKey(ALIAS,null);
        KeyGenerator g=KeyGenerator.getInstance("AES","AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return g.generateKey();
    }
    void save(String origin,String token) throws Exception {
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());
        cipher.updateAAD(origin.getBytes(StandardCharsets.UTF_8));
        byte[] result=cipher.doFinal(token.getBytes(StandardCharsets.UTF_8));
        storage.edit().putString("site",origin).putString("iv",Base64.encodeToString(cipher.getIV(),2))
            .putString("token",Base64.encodeToString(result,2)).apply();
    }
    void load(){
        if(!storage.contains("token"))return;
        try{
            String origin=storage.getString("site","");
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(storage.getString("iv",""),2)));
            cipher.updateAAD(origin.getBytes(StandardCharsets.UTF_8));
            secret.setText(new String(cipher.doFinal(Base64.decode(storage.getString("token",""),2)),StandardCharsets.UTF_8));
            site.setText(origin);bound=origin;
            status.setText(bound.isEmpty()?"Token ready. Enter your gateway address and test the connection.":"Saved pairing · test to refresh the model list");
        }catch(Exception e){status.setText("Unable to recover pairing. Create a new phone token.");}
    }
    void forget(){
        cancel();bound="";storage.edit().clear().apply();site.setText("");secret.setText("");
        status.setText("Forgot local pairing. Rotate MOBILEPILOT_TOKEN on the server to revoke it.");
    }
}
