package com.hiera.agent;

import java.util.Map;
import java.util.function.Function;

/**
 * A tool an agent may call. Tools are the unit of capability and the unit of permission
 * checks (a tenant allow-lists which tools an agent may use).
 */
public record Tool(String name, String description, Function<Map<String, String>, String> handler) {

    public String invoke(Map<String, String> arguments) {
        return handler.apply(arguments);
    }
}
