package com.hiera.agent;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * In-process MCP-style tool gateway. It filters tools by an allow-list so an agent only sees
 * capabilities its tenant granted.
 */
public class ToolGateway {

    private final Map<String, Tool> tools = new LinkedHashMap<>();

    public ToolGateway register(Tool tool) {
        tools.put(tool.name(), tool);
        return this;
    }

    public List<Tool> visibleTo(Set<String> allowed) {
        return tools.values().stream()
                .filter(tool -> allowed.contains(tool.name()))
                .toList();
    }

    public String invoke(Set<String> allowed, String name, Map<String, String> arguments) {
        if (!allowed.contains(name)) {
            throw new SecurityException("Tool not allowed for this agent: " + name);
        }
        return Optional.ofNullable(tools.get(name))
                .orElseThrow(() -> new IllegalArgumentException("Unknown tool: " + name))
                .invoke(arguments);
    }
}
