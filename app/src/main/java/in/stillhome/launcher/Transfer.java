package in.stillhome.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.widget.EditText;
import android.text.InputType;
import android.content.*;
import android.database.Cursor;
import android.graphics.Typeface;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.io.*;
import java.util.*;

/** Use only document URIs explicitly selected by the owner. */
final class Transfer {
    final Home h;
    final SharedPreferences p;
    static final int EXPORT=400,IMPORT=401,FONT=410;
    Transfer(Home home){h=home;p=h.p;}
    static File font(Context c,String id){
        if(!id.matches(ConfigFile.ID))throw new IllegalArgumentException();
        return new File(c.getFilesDir(),"font-"+id);
    }
    void page(){
        h.hint("Save a personal copy of your layouts, app names, hidden apps, timer rules, profiles, schedules and imported fonts. Backups include any Ignore phrase. Keep them private.");
        h.hint("New backups require a password. Keep it safe. Still cannot recover it. Photos, local style presets and device locks stay on this phone.");
        h.link("Export encrypted settings",()->pick(EXPORT));
        h.link("Restore settings",()->pick(IMPORT));
        h.section("Stays on this phone");
        h.hint("History, time used, temporary sessions, Android permissions and tracking consent are excluded. Restoring replaces settings and resets current timer counters. Saved reports stay on the phone.");
    }
    void chooseFont(int part){pick(FONT+1+part);}
    void pick(int code){
        Intent i=new Intent(code==EXPORT?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType(code==EXPORT?"application/octet-stream":"*/*");
        if(code==EXPORT)i.putExtra(Intent.EXTRA_TITLE,"Still-settings.still");
        try{h.startActivityForResult(i,code);}catch(ActivityNotFoundException e){h.say("No file picker available");}
    }
    static byte[] read(InputStream stream,int max)throws IOException{
        if(stream==null)throw new IOException();
        try(InputStream in=stream;ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[16384];int n;
            while((n=in.read(buf))!=-1){
                if(n==0||out.size()+n>max)throw new IOException();
                out.write(buf,0,n);
            }
            return out.toByteArray();
        }
    }
    static boolean isFont(byte[] bytes){
        if(bytes.length<12)return false;
        int sig=((bytes[0]&255)<<24)|((bytes[1]&255)<<16)|((bytes[2]&255)<<8)|(bytes[3]&255);
        return sig==0x00010000 || sig==0x4f54544f || sig==0x74727565;
    }
    String install(byte[] bytes)throws IOException{
        if(!isFont(bytes)||bytes.length>ConfigFile.FONT)throw new IOException();
        String id=UUID.randomUUID().toString();File dest=font(h,id);
        boolean ok=false;
        try{
            try(OutputStream out=new FileOutputStream(dest)){out.write(bytes);}
            if(new Typeface.Builder(dest).build()==null)throw new IOException();
            ok=true;return id;
        }finally{if(!ok)dest.delete();}
    }
    String title(Uri uri){
        try(Cursor c=h.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(c!=null && c.moveToFirst()){
                String name=c.getString(0).replaceAll("(?i)\\.(otf|ttf)$","").trim();
                if(!name.isEmpty())return name.substring(0,Math.min(64,name.length()));
            }
        }catch(RuntimeException ignored){}
        return "Imported font";
    }
    void ui(Runnable job){h.handler.post(()->{if(!h.isDestroyed()&&!h.isFinishing())job.run();});}
    void password(boolean create,java.util.function.Consumer<char[]> task){
        EditText edit=new EditText(h);
        edit.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        edit.setSingleLine();edit.setHint("Password");
        AlertDialog d=new AlertDialog.Builder(h,h.dialogStyle).setTitle(create?"Set a backup password":"Unlock backup")
            .setMessage(create?"Use at least 10 characters. You will need this password to restore your settings.":"Enter the password you used for this file.")
            .setView(edit).setNegativeButton("Cancel",null).setPositiveButton(create?"Encrypt":"Unlock",null).create();
        h.modal=d;d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(edit.length()<(create?10:1)){edit.setError("Enter a longer password");return;}
            char[] chars=new char[edit.length()];edit.getText().getChars(0,edit.length(),chars,0);
            edit.setText("");d.dismiss();task.accept(chars);
        });
    }
    void result(int code,int result,Intent intent){
        if(code<EXPORT||result!=Activity.RESULT_OK||intent==null||intent.getData()==null)return;
        Uri uri=intent.getData();
        if(!"content".equals(uri.getScheme())){h.say("Choose a document from Files");return;}
        if(code==IMPORT){
            h.confirm("Restore this backup?","Only open a trusted Still backup. It can include fonts. This replaces profiles and wallpapers, removes local wallpaper photos and resets timer counts. Originals in your gallery and recorded history are kept.",
                "Restore",()->run(code,uri,null,null));
        }else if(code==EXPORT)password(true,secret->run(code,uri,secret,null));
        else run(code,uri,null,null);
    }
    void run(int code,Uri uri,char[] secret,byte[] encrypted){
        h.loader.execute(()->{
            try{
                ContentResolver resolver=h.getContentResolver();
                if(code==EXPORT){
                    ConfigFile file=new ConfigFile();
                    int total=0;
                    for(Map.Entry<String,?> a:p.getAll().entrySet()){
                        String k=a.getKey();
                        if(ConfigFile.keep(k) && !(ConfigFile.wall(k)&&!Scene.portable(a.getValue())))file.options.put(k,a.getValue());
                        if(k.startsWith("type.")){
                            String id=k.substring(5);
                            byte[] bytes=read(new FileInputStream(font(h,id)),ConfigFile.FONT);
                            total+=bytes.length;
                            if(total>ConfigFile.MAX)throw new IOException();
                            file.fonts.put(id,bytes);
                        }
                    }
                    byte[] bytes=Vault.seal(file.encode(),secret);
                    try(OutputStream out=resolver.openOutputStream(uri,"wt")){
                        if(out==null)throw new IOException();out.write(bytes);
                    }
                    ui(()->h.say("Settings exported"));
                }else if(code==IMPORT){
                    byte[] data=encrypted==null?read(resolver.openInputStream(uri),ConfigFile.MAX+48):encrypted;
                    boolean locked=Vault.locked(data);
                    if(locked && secret==null){
                        ui(()->password(false,chars->run(code,uri,chars,data)));return;
                    }
                    ConfigFile file=ConfigFile.decode(locked?Vault.open(data,secret):data);
                    Map<String,String> installed=new HashMap<>();
                    try{
                        for(String id:file.fonts.keySet())installed.put(id,install(file.fonts.get(id)));
                    }catch(Exception e){
                        for(String id:installed.values())font(h,id).delete();
                        throw e;
                    }
                    ui(()->restore(file.options,installed));
                }else{
                    String name=title(uri);
                    String id=install(read(resolver.openInputStream(uri),ConfigFile.FONT));
                    ui(()->{
                        SharedPreferences.Editor e=p.edit().putString("type."+id,name);
                        if(code>FONT&&code<=FONT+4)e.putString("file"+(code-FONT-1),id);
                        e.apply();h.redraw();h.say("Imported "+name);
                    });
                }
            }catch(Exception|OutOfMemoryError failure){
                ui(()->h.say(code>=FONT?"Choose a valid TTF or OTF file up to 5 MB":
                    code==IMPORT?"Incorrect password or damaged backup. Settings unchanged.":"Export failed. Check storage and the 24 MB backup limit."));
            }finally{if(secret!=null)Arrays.fill(secret,(char)0);}
        });
    }
    void restore(Map<String,Object> options,Map<String,String> remap){
        List<String> previous=h.design.fonts();
        SharedPreferences.Editor e=p.edit().clear().putBoolean("welcome",true);
        for(String key:new String[]{"notify","stats","history","secureSettings","secureHidden"})e.putBoolean(key,h.on(key,false));
        for(Map.Entry<String,Object> a:options.entrySet()){
            String k=a.getKey();Object value=a.getValue();
            if(k.startsWith("type."))k="type."+remap.get(k.substring(5));
            if(k.startsWith("file"))value=remap.get((String)value);
            ProfileStore.put(e,k,value);
        }
        e.apply();h.design.cache.clear();h.walls.cleanup();
        for(String id:previous)font(h,id).delete();
        h.profiles.sync(false);h.indexApps();h.root();h.say("Settings restored");
    }
}