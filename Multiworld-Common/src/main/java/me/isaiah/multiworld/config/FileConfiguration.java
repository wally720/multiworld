/**
 * Isaiah's Configuration File Format
 * Tiny two file YAML-like configuration parser
 * 
 * Unlicense
 */
package me.isaiah.multiworld.config;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

public class FileConfiguration extends Configuration {

    private File file;

    private final List<Integer> blanks = new ArrayList<>();
    private final LinkedHashMap<String, String> scalarText = new LinkedHashMap<>();
    private final LinkedHashMap<String, List<String>> listText = new LinkedHashMap<>();
    private boolean unsupportedLine;

    public FileConfiguration(LinkedHashMap<String, Object> contentMap) {
        super(contentMap);
    }
    
    public FileConfiguration() {
    	
    }

    /**
     * Creates a new {@link FileConfigurationNew} from a {@link File}
     */
    public FileConfiguration(File f) throws IOException {
    	this.file = f;
    	this.loadFile(f);
    }
    
    public void loadFile(File f) throws IOException {
        this.file = f;
        blanks.clear();
        scalarText.clear();
        listText.clear();
        unsupportedLine = false;
        this.contentMap = new LinkedHashMap<>();

        if ( !(f.isFile() && f.exists()) ) {
        	return;
        }
        
        List<String> list = Files.readAllLines(f.toPath());

        ArrayList<String> sections = new ArrayList<>();
        ArrayList<Integer> indents = new ArrayList<>();
        
        for (int i = 0; i < list.size(); i++) {
            String line = list.get(i);
            if (line.trim().startsWith("#")) {
                contentMap.put(line.trim() + ":" + i, i);
                continue;
            }
            if (line.trim().isEmpty()) {
                blanks.add(i);
                continue;
            }

            if (line.indexOf(':') != -1) {

                int colon = line.indexOf(':');
                if (line.trim().startsWith("gamerule_") && line.indexOf(':', colon + 1) >= 0) {
                    colon = line.indexOf(':', colon + 1);
                }
                String rawKey = line.substring(0, colon);
                int indent = rawKey.length() - rawKey.stripLeading().length();
                while (!indents.isEmpty() && indent <= indents.get(indents.size() - 1)) {
                    indents.remove(indents.size() - 1);
                    sections.remove(sections.size() - 1);
                }
                sections.add(rawKey.trim());
                indents.add(indent);
                String key = String.join(".", sections);
                if (contentMap.containsKey(key)) unsupportedLine = true;
                String value = line.substring(colon + 1).trim();

                if (value.isEmpty()) {
                    if (i + 1 < list.size() && list.get(i + 1).trim().startsWith("- ")) {
                        ArrayList<Object> o = new ArrayList<>();
                        List<String> entries = new ArrayList<>();
                        int b = i + 1;
                        while (b < list.size() && list.get(b).trim().startsWith("- ")) {
                            String entry = list.get(b).trim().substring(2).trim();
                            entries.add(entry);
                            o.add(parseLine(entry));
                            b++;
                        }
                        contentMap.put(key, o);
                        scalarText.remove(key);
                        listText.put(key, entries);
                        i = b - 1;
                        continue;
                    }
                }
                
                contentMap.put(key, parseLine(value));
                scalarText.put(key, value);
                listText.remove(key);
            } else {
                unsupportedLine = true;
            }
        }
    }

    @Override
    public void save() throws IOException {
        save(file);
    }
    
    public static String getTextAfterLastDot(String str) {
        int lastIndex = str.lastIndexOf(".");
        if (lastIndex != -1) {
            return str.substring(lastIndex + 1);
        } else {
            return "";
        }
    }

    @Override
    public void save(File to) throws IOException {
        write(to, false);
    }

    public void saveNew() throws IOException {
        write(file, true);
    }

    public boolean hasUnsupportedSyntax() {
        return unsupportedLine;
    }

    @Override
    public String getString(String key) {
        return is_set(key) && scalarText.containsKey(key) ? scalarText.get(key) : super.getString(key);
    }

    @Override
    public void set(String key, Object value) {
        scalarText.remove(key);
        listText.remove(key);
        super.set(key, value);
    }

    private void write(File to, boolean createOnly) throws IOException {
        if (unsupportedLine) {
            throw new IOException("Cannot safely rewrite unsupported configuration syntax: " + file);
        }
        StringBuilder raw = new StringBuilder();
        Set<String> emitted = new HashSet<>();
        for (String key : orderedKeys(contentMap.keySet())) {
            if (key.startsWith("#")) {
                raw.append(key, 0, key.lastIndexOf(':')).append('\n');
                continue;
            }
            String prefix = "";
            int indent = 0;
            for (String component : key.split("\\.", -1)) {
                prefix = indent == 0 ? component : prefix + "." + component;
                if (emitted.add(prefix)) {
                    raw.append(repeat(" ", indent)).append(component).append(':');
                    if (prefix.equals(key) && !hasSection(key)) {
                        Object value = contentMap.get(key);
                        if (value instanceof List) {
                            List<?> entries = (List<?>) value;
                            List<String> original = listText.get(key);
                            if (original != null && original.stream().map(this::parseLine).toList().equals(entries)) {
                                entries = original;
                            }
                            for (Object item : entries) {
                                raw.append('\n').append(repeat(" ", indent + 4)).append("- ").append(item);
                            }
                        } else {
                            raw.append(' ').append(scalarText.getOrDefault(key, String.valueOf(value)));
                        }
                    }
                    raw.append('\n');
                }
                indent += 4;
            }
        }
        StringBuilder output = new StringBuilder();
        int lineNumber = 0;
        for (String line : raw.toString().split("\n")) {
            while (blanks.contains(lineNumber)) {
                output.append('\n');
                lineNumber++;
            }
            output.append(line).append('\n');
            lineNumber++;
        }
        Path target = to.toPath().toAbsolutePath();
        Path temporary = Files.createTempFile(target.getParent(), ".multiworld-", ".tmp");
        try {
            Files.write(temporary, output.toString().getBytes(StandardCharsets.UTF_8));
            if (createOnly) {
                // Publish the completed file without replacing a destination created concurrently.
                Files.createLink(target, temporary);
            } else {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private List<String> orderedKeys(Iterable<String> keys) {
        LinkedHashMap<String, List<String>> groups = new LinkedHashMap<>();
        for (String key : keys) {
            int dot = key.startsWith("#") ? -1 : key.indexOf('.');
            String section = dot < 0 ? key : key.substring(0, dot);
            List<String> group = groups.computeIfAbsent(section, ignored -> new ArrayList<>());
            group.add(dot < 0 ? "" : key.substring(dot + 1));
        }
        List<String> ordered = new ArrayList<>();
        for (String section : groups.keySet()) {
            List<String> group = groups.get(section);
            if (group.remove("")) {
                ordered.add(section);
            }
            for (String child : orderedKeys(group)) {
                ordered.add(section + "." + child);
            }
        }
        return ordered;
    }

    private Object parseLine(String val) {
        if (val.equalsIgnoreCase("true") || val.equalsIgnoreCase("false")) return Boolean.valueOf(val);
        else {
            try { return Integer.valueOf(val);} catch (NumberFormatException ignore){}
            try { return Long.valueOf(val);   } catch (NumberFormatException ignore){}
            try { return Double.valueOf(val); } catch (NumberFormatException ignore){}
            return val;
        }
    }
    
    public String repeat(String str, int n) {
    	StringBuilder sb = new StringBuilder();
    	for (int i = 0; i < n; i++) {
    	    sb.append(str);
    	}
    	return sb.toString();
    }

}
