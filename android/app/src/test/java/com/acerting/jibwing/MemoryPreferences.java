package com.acerting.jibwing;

import android.content.SharedPreferences;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** SharedPreferences kept in memory, for code that keeps its settings there (Android's own needs a device). */
final class MemoryPreferences implements SharedPreferences {
    private final Map<String,Object> values=new HashMap<>();

    @Override public Map<String,?> getAll(){return new HashMap<>(values);}
    @Override public String getString(String key,String fallback){return (String)values.getOrDefault(key,fallback);}
    @SuppressWarnings("unchecked")
    @Override public Set<String> getStringSet(String key,Set<String> fallback){return (Set<String>)values.getOrDefault(key,fallback);}
    @Override public int getInt(String key,int fallback){return (Integer)values.getOrDefault(key,fallback);}
    @Override public long getLong(String key,long fallback){return (Long)values.getOrDefault(key,fallback);}
    @Override public float getFloat(String key,float fallback){return (Float)values.getOrDefault(key,fallback);}
    @Override public boolean getBoolean(String key,boolean fallback){return (Boolean)values.getOrDefault(key,fallback);}
    @Override public boolean contains(String key){return values.containsKey(key);}
    @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener){throw new UnsupportedOperationException();}
    @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener){throw new UnsupportedOperationException();}

    @Override public Editor edit() {
        Map<String,Object> changes=new HashMap<>();
        return new Editor() {
            @Override public Editor putString(String key,String value){changes.put(key,value);return this;}
            @Override public Editor putStringSet(String key,Set<String> value){changes.put(key,value);return this;}
            @Override public Editor putInt(String key,int value){changes.put(key,value);return this;}
            @Override public Editor putLong(String key,long value){changes.put(key,value);return this;}
            @Override public Editor putFloat(String key,float value){changes.put(key,value);return this;}
            @Override public Editor putBoolean(String key,boolean value){changes.put(key,value);return this;}
            @Override public Editor remove(String key){throw new UnsupportedOperationException();}
            @Override public Editor clear(){throw new UnsupportedOperationException();}
            @Override public boolean commit(){values.putAll(changes);return true;}
            @Override public void apply(){values.putAll(changes);}
        };
    }
}
