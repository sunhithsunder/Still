package in.stillhome.launcher;

import java.io.*;
import java.util.*;
import java.util.zip.CRC32;

/** A bounded, typed backup. Only known settings are accepted, never serialized objects. */
final class ConfigFile {
    static final int MAX=24*1024*1024,FONT=5*1024*1024;
    static final String ID="[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";
    static final String MAGIC="Still settings 1";
    static final Set<String> BOOL=ProfileStore.set("auto fade bold 24 search keyboard headers scroll shortcut feedback progressive allDay progress hc themeAuto only single jump emergency strict");
    static final Set<String> TEXT=ProfileStore.set("phrase expiry profiles base active");
    static final Set<String> OMIT=ProfileStore.set("temp expires manualUntil notify stats history welcome allPause secureSettings secureHidden");
    final Map<String,Object> options=new TreeMap<>();
    final Map<String,byte[]> fonts=new TreeMap<>();
    static boolean wall(String k){return k.equals("wall")||k.startsWith("slot.")&&k.endsWith(".wall");}
    static boolean keep(String k){
        if(k.startsWith("slot.")){
            int dot=k.indexOf('.',5);
            return dot>5 && ProfileStore.local(k.substring(dot+1),false);
        }
        return !OMIT.contains(k) && (!k.contains(":")||ProfileStore.local(k,false));
    }
    static void require(boolean good)throws IOException{if(!good)throw new IOException("Invalid settings");}
    static boolean range(int v,int a,int b){return a<=v && v<=b;}
    static boolean number(String k,int n){
        if(k.matches("colour[0-3]|canvas"))return (n>>>24)==255;
        if(k.matches("letters[0-3]?"))return range(n,-4,14);
        if(k.matches("opacity[0-3]"))return range(n,5,100);
        if(k.matches("theme|font[0-3]?|format|delay"))return range(n,0,3);
        if(k.matches("align[0-3]?|pos[0-3]?|sensitivity|historyPeriod|screenPeriod|mode"))return range(n,0,2);
        if(k.matches("gesture[0-5]"))return range(n,0,10);
        if(k.matches("swipe[0-3]|order|hand|strength"))return range(n,0,2);
        if(k.matches("weight[0-3]"))return range(n,0,9);
        if(k.matches("offsetX[0-3]"))return range(n,-120,120);
        if(k.matches("offsetY[0-3]"))return range(n,-180,180);
        if(k.matches("deleteDelay|holdIgnore"))return range(n,0,3);
        if(k.matches("dawn|dusk"))return range(n,0,1439);
        if(k.equals("rank"))return range(n,1,9999);
        if(k.equals("gap"))return range(n,0,120);
        if(k.matches("from|to|start|end"))return range(n,0,1439);
        if(k.equals("days"))return range(n,0,127);
        if(k.matches("limit|session|cool|launchCap|dow[0-6]|maxMinutes|maxCount"))return range(n,0,1440);
        switch(k){
            case "weekly":return range(n,0,10080);
            case "warn":case "clockStyle":return range(n,0,4);
            case "size":return range(n,14,38);
            case "clockSize":return range(n,24,112);
            case "dateSize":return range(n,12,30);
            case "batterySize":return range(n,10,28);
            case "space":return range(n,4,28);
            case "margin":return range(n,12,60);
            case "reset":return range(n,0,23);
            default:return false;
        }
    }
    void validate()throws IOException{
        require(options.size()<=20000 && fonts.size()<=64);
        Set<String> ids=new HashSet<>();ids.add(ProfileStore.DEFAULT);
        Object profiles=options.getOrDefault("profiles","");
        require(profiles instanceof String);
        if(!profiles.equals(""))for(String id:profiles.toString().split(",",-1))
            require(id.matches(ID) && ids.add(id) && options.containsKey("profile."+id));
        for(String key:new String[]{"base","active"})require(ids.contains(options.getOrDefault(key,ProfileStore.DEFAULT)));
        for(String id:fonts.keySet())require(id.matches(ID) && options.containsKey("type."+id));
        for(Map.Entry<String,Object> item:options.entrySet()){
            String k=item.getKey();Object v=item.getValue();
            require(k.length()<=512 && keep(k));
            if(k.startsWith("slot.")){
                int i=k.indexOf('.',5);
                String id=k.substring(5,i);
                require(ids.contains(id) && !id.equals(options.getOrDefault("active",ProfileStore.DEFAULT)));
                k=k.substring(i+1);
            }
            int colon=k.indexOf(':');
            if(colon>=0){
                String id=k.substring(colon+1);
                require(id.matches("[a-zA-Z0-9_][a-zA-Z0-9_.]*|#"+ID));
                k=k.substring(0,colon);
                require(ProfileStore.CONFIG.contains(k));
            }else if(k.contains(".")){
                int dot=k.indexOf('.');
                String id=k.substring(dot+1);
                k=k.substring(0,dot);
                if(k.equals("type"))require(fonts.containsKey(id));
                else require(ids.contains(id) && k.matches("profile|from|to|days"));
            }else require(!ProfileStore.CONFIG.contains(k) && !k.matches("profile|type|from|to"));
            if(k.matches("file[0-3]"))require(v instanceof String && fonts.containsKey(v));
            if(k.equals("group"))require(v instanceof String && v.toString().matches("#"+ID));
            if(k.equals("wall")){require(Scene.portable(v));continue;}
            if(TEXT.contains(k)||k.matches("profile|type|target[0-5]|name|group|groupName|fav|file[0-3]|category|remind")){
                require(v instanceof String && (k.equals("fav")||k.equals("profiles")||v.toString().length()<=256));
            }else if(BOOL.contains(k)||k.matches("bold[0-3]|hide|exclude")||
                    (ProfileStore.LOCAL.contains(k)&&!k.equals("mode")))require(v instanceof Boolean);
            else require(v instanceof Integer && number(k,(Integer)v));
        }
    }
    byte[] encode()throws IOException{
        validate();
        ByteArrayOutputStream buffer=new ByteArrayOutputStream();
        DataOutputStream out=new DataOutputStream(buffer);
        out.writeUTF(MAGIC);out.writeInt(options.size());
        for(Map.Entry<String,Object> item:options.entrySet()){
            out.writeUTF(item.getKey());Object v=item.getValue();
            if(v instanceof String){out.writeByte(1);out.writeUTF((String)v);}
            else if(v instanceof Boolean){out.writeByte(2);out.writeBoolean((Boolean)v);}
            else{out.writeByte(3);out.writeInt((Integer)v);}
            require(buffer.size()<=MAX-8);
        }
        out.writeInt(fonts.size());
        for(Map.Entry<String,byte[]> item:fonts.entrySet()){
            byte[] data=item.getValue();require(range(data.length,12,FONT));
            out.writeUTF(item.getKey());out.writeInt(data.length);
            require(buffer.size()+data.length<=MAX-4);out.write(data);
        }
        CRC32 crc=new CRC32();crc.update(buffer.toByteArray());
        out.writeInt((int)crc.getValue());return buffer.toByteArray();
    }
    static ConfigFile decode(byte[] data)throws IOException{
        require(range(data.length,12,MAX));
        CRC32 crc=new CRC32();crc.update(data,0,data.length-4);
        DataInputStream in=new DataInputStream(new ByteArrayInputStream(data));
        require(MAGIC.equals(in.readUTF()));
        ConfigFile file=new ConfigFile();
        int count=in.readInt();require(range(count,0,20000));
        for(int i=0;i<count;i++){
            String k=in.readUTF();Object v;
            switch(in.readUnsignedByte()){
                case 1:v=in.readUTF();break;
                case 2:int bit=in.readUnsignedByte();require(bit<=1);v=bit==1;break;
                case 3:v=in.readInt();break;
                default:throw new IOException();
            }
            require(file.options.put(k,v)==null);
        }
        int total=in.readInt();require(range(total,0,64));
        for(int i=0;i<total;i++){
            String id=in.readUTF();int length=in.readInt();
            require(id.matches(ID) && range(length,12,FONT) && length<=in.available()-4);
            byte[] bytes=new byte[length];in.readFully(bytes);
            require(file.fonts.put(id,bytes)==null);
        }
        require(in.available()==4 && in.readInt()==(int)crc.getValue());
        file.validate();return file;
    }
}
