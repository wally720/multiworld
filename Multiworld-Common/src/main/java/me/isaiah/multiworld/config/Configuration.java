/**
 * Isaiah's Configuration File Format
 * Tiny two file YAML-like configuration parser
 * 
 * Unlicense
 */
package me.isaiah.multiworld.config;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

@SuppressWarnings("unchecked")
public class Configuration {

    protected LinkedHashMap<String, Object> contentMap;

    public Configuration() {
    }

    public Configuration(LinkedHashMap<String, Object> contentMap) {
        this.contentMap = contentMap;
    }

    /**
     */
    public <T> T getOrDefault(String key, T defaul) {
        return (T) contentMap.getOrDefault(key, defaul);
    }

    /**
     */
    public <T> T get(Class<T> type, String key) {
        return (T) contentMap.get(key);
    }

    /**
     */
    public Object getObject(String key) {
        return contentMap.get(key);
    }

    /**
     */
    public String getString(String key) {
        return (String) contentMap.get(key);
    }

    /**
     */
    public boolean getBoolean(String key) {
        return (Boolean) contentMap.get(key);
    }

    /**
     */
    public int getInt(String key) {
        return ((Number) contentMap.get(key)).intValue();
    }

    /**
     */
    public double getDouble(String key) {
        return ((Number) contentMap.get(key)).doubleValue();
    }

    /**
     */
    public long getLong(String key) {
        return ((Number) contentMap.get(key)).longValue();
    }
    
    /**
     */
    public boolean is_set(String key) {
    	return contentMap.containsKey(key);
    } 

    /**
     * @param key - key with which the specified value is to be associated
     * @param value - value to be associated with the specified key
     * 
     * @return the previous value, or null.
     */
    public void set(String key, Object value) {
        contentMap.put(key, value);
    }

    public void save(File to) throws IOException {
    }

    public void save() throws IOException {
    }
    
    /**
     * Removes every key under the given section prefix (e.g. "portals.myPortal").
     */
	public void removeSection(String sect) {
		contentMap.keySet().removeIf(k -> k.equals(sect) || k.startsWith(sect + "."));
	}

    /**
     */
	public boolean hasSection(String sect) {
		for (String s : contentMap.keySet()) {
            if (s.startsWith(sect + ".")) {
				return true;
			}
		}
		return false;
	}

	public LinkedHashMap<String, Object> getSection(String sect) {
	    LinkedHashMap<String, Object> contentMapSection = new LinkedHashMap<>();
	    
	    for (Map.Entry<String, Object> entry : contentMap.entrySet()) {
            if (entry.getKey().startsWith(sect + ".")) {
                String key = entry.getKey().substring(sect.length() + 1);
                String child = key.split(Pattern.quote("."), 2)[0];
                contentMapSection.put(child, entry.getValue());
	        }
	    }
	    
	    return contentMapSection;
	}

}
