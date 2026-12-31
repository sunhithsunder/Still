package android.content;
import java.util.*;
 public class SharedPreferences {
 private Map<String,Object> map=new HashMap<>();
 public boolean contains(String s){return map.containsKey(s);}
 public int getInt(String s,int d){return (int)map.getOrDefault(s,d);}
 public long getLong(String s,long d){return (long)map.getOrDefault(s,d);}
 public String getString(String s,String d){return (String)map.getOrDefault(s,d);}
 public boolean getBoolean(String s,boolean d){return (boolean)map.getOrDefault(s,d);}
 public Map<String,?> getAll(){return new HashMap<>(map);}
 public Editor edit(){return new Editor();}
 public class Editor{
 Map<String,Object> changes=new HashMap<>();
 public Editor putInt(String s,int v){changes.put(s,v);return this;}
 public Editor putLong(String s,long v){changes.put(s,v);return this;}
 public Editor putString(String s,String v){changes.put(s,v);return this;}
 public Editor putBoolean(String s,boolean v){changes.put(s,v);return this;}
 public Editor remove(String s){changes.put(s,null);return this;}
 public void apply(){changes.forEach((k,v)->{if(v==null)map.remove(k);else map.put(k,v);});}
 }
 }