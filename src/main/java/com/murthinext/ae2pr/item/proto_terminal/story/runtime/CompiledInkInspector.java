package com.murthinext.ae2pr.item.proto_terminal.story.runtime;

import com.bladecoder.ink.runtime.Story;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

// 对编译后的 Ink 脚本执行静态加载校验并提取初始变量
public final class CompiledInkInspector {

    private final Story story;
    private final Map<String, Object> defaultVariables;

    private CompiledInkInspector(Story story, Map<String, Object> defaultVariables) {
        this.story = story;
        this.defaultVariables = defaultVariables;
    }

    public static CompiledInkInspector inspect(String programJson) {
        try {
            Story story = new Story(programJson);
            StoryFunctions.bindAll(story, StoryRuntimeContext.validation("?"));
            if (story.getVariablesState().get("player_name") != null) {
                story.getVariablesState().set("player_name", "?");
            }
            Map<String, Object> defaults = new LinkedHashMap<>();
            JsonElement variables = JsonParser.parseString(story.getState().toJson())
                    .getAsJsonObject()
                    .get("variablesState");
            if (variables != null && variables.isJsonObject()) {
                for (String name : variables.getAsJsonObject().keySet()) {
                    Object value = story.getVariablesState().get(name);
                    if (value instanceof Boolean || value instanceof Number || value instanceof String) {
                        defaults.put(name, StoryValue.normalize(value));
                    }
                }
            }
            return new CompiledInkInspector(story, Collections.unmodifiableMap(defaults));
        } catch (Exception exception) {
            throw new IllegalArgumentException("Failed to inspect compiled Ink story", exception);
        }
    }

    public boolean hasEntry(String entry) {
        return story.hasFunction(entry);
    }

    public Object variable(String name) {
        return story.getVariablesState().get(name);
    }

    public Map<String, Object> defaultVariables() {
        return defaultVariables;
    }
}
