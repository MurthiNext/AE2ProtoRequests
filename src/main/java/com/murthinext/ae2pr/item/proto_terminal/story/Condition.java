package com.murthinext.ae2pr.item.proto_terminal.story;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunction;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctionCall;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryFunctions;
import com.murthinext.ae2pr.item.proto_terminal.story.runtime.StoryValue;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

public sealed interface Condition {

    interface ServerEvalContext {

        boolean completed(String nodeId);

        Object variable(String name);

        Object evaluateFunction(StoryFunctionCall call);

        boolean matchesInventory(String key);
    }

    boolean matches(Runner runner, Predicate<String> inventory);

    boolean matches(ServerEvalContext context);

    default List<String> inventoryKeys() {
        return List.of();
    }

    default List<StoryFunctionCall> serverFunctionCalls() {
        return List.of();
    }

    default void validate(Set<String> nodes, Runner runner) {}

    record Constant(boolean value) implements Condition {

        @Override
        public boolean matches(Runner runner, Predicate<String> inventory) {
            return value;
        }

        @Override
        public boolean matches(ServerEvalContext context) {
            return value;
        }
    }

    record Group(boolean all, List<Condition> conditions) implements Condition {

        @Override
        public boolean matches(Runner runner, Predicate<String> inventory) {
            return all
                    ? conditions.stream().allMatch(condition -> condition.matches(runner, inventory))
                    : conditions.stream().anyMatch(condition -> condition.matches(runner, inventory));
        }

        @Override
        public boolean matches(ServerEvalContext context) {
            return all
                    ? conditions.stream().allMatch(condition -> condition.matches(context))
                    : conditions.stream().anyMatch(condition -> condition.matches(context));
        }

        @Override
        public List<String> inventoryKeys() {
            return conditions.stream()
                    .flatMap(condition -> condition.inventoryKeys().stream())
                    .distinct()
                    .toList();
        }

        @Override
        public List<StoryFunctionCall> serverFunctionCalls() {
            return conditions.stream()
                    .flatMap(condition -> condition.serverFunctionCalls().stream())
                    .distinct()
                    .toList();
        }

        @Override
        public void validate(Set<String> nodes, Runner runner) {
            conditions.forEach(condition -> condition.validate(nodes, runner));
        }
    }

    record Not(Condition condition) implements Condition {

        @Override
        public boolean matches(Runner runner, Predicate<String> inventory) {
            return !condition.matches(runner, inventory);
        }

        @Override
        public boolean matches(ServerEvalContext context) {
            return !condition.matches(context);
        }

        @Override
        public List<String> inventoryKeys() {
            return condition.inventoryKeys();
        }

        @Override
        public List<StoryFunctionCall> serverFunctionCalls() {
            return condition.serverFunctionCalls();
        }

        @Override
        public void validate(Set<String> nodes, Runner runner) {
            condition.validate(nodes, runner);
        }
    }

    record Completed(String id) implements Condition {

        @Override
        public boolean matches(Runner runner, Predicate<String> inventory) {
            return runner.completed(id);
        }

        @Override
        public boolean matches(ServerEvalContext context) {
            return context.completed(id);
        }

        @Override
        public void validate(Set<String> nodes, Runner runner) {
            if (!nodes.contains(id)) {
                throw new IllegalArgumentException("Condition references missing story node: " + id);
            }
        }
    }

    record Variable(String name, String operator, Object expected) implements Condition {

        @Override
        public boolean matches(Runner runner, Predicate<String> inventory) {
            return compareValues(runner.variable(name), operator, expected);
        }

        @Override
        public boolean matches(ServerEvalContext context) {
            return compareValues(context.variable(name), operator, expected);
        }

        @Override
        public void validate(Set<String> nodes, Runner runner) {
            Object value = runner.variable(name);
            if (value == null
                    || (expected instanceof Number) != (value instanceof Number)
                    || (expected instanceof Boolean) != (value instanceof Boolean)) {
                throw new IllegalArgumentException("Condition variable is undeclared or has mismatched type: " + name);
            }
        }
    }

    record Function(StoryFunctionCall call, String operator, Object expected) implements Condition {

        @Override
        public boolean matches(Runner runner, Predicate<String> inventory) {
            return compareValues(runner.evaluateFunction(call), operator, expected);
        }

        @Override
        public boolean matches(ServerEvalContext context) {
            return compareValues(context.evaluateFunction(call), operator, expected);
        }

        @Override
        public List<StoryFunctionCall> serverFunctionCalls() {
            Optional<StoryFunction> fn = StoryFunctions.get(call.name());
            return fn.isPresent() && fn.get().requiresServer() ? List.of(call) : List.of();
        }

        @Override
        public void validate(Set<String> nodes, Runner runner) {
            StoryFunction fn = StoryFunctions.get(call.name())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Condition references unregistered story function: " + call.name()));
            if (!fn.acceptsArity(call.args().size())) {
                throw new IllegalArgumentException("Condition function '" + call.name() + "' expects " + fn.arity()
                        + " arguments, got " + call.args().size());
            }
        }
    }

    record Inventory(String key) implements Condition {

        @Override
        public boolean matches(Runner runner, Predicate<String> inventory) {
            return inventory.test(key);
        }

        @Override
        public boolean matches(ServerEvalContext context) {
            return context.matchesInventory(key);
        }

        @Override
        public List<String> inventoryKeys() {
            return List.of(key);
        }
    }

    private static boolean compareValues(Object value, String operator, Object expected) {
        if (value instanceof Number actual && expected instanceof Number number) {
            int compare = Double.compare(actual.doubleValue(), number.doubleValue());
            return switch (operator) {
                case "at_least" -> compare >= 0;
                case "at_most" -> compare <= 0;
                default -> compare == 0;
            };
        }
        return "equals".equals(operator) && expected.equals(value);
    }

    static Condition parse(JsonElement element) {
        return parse(element, 0);
    }

    private static Condition parse(JsonElement element, int depth) {
        if (element == null) {
            return new Constant(true);
        }
        if (depth > 16) {
            throw new IllegalArgumentException("Story condition is nested too deeply");
        }
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isBoolean()) {
            return new Constant(element.getAsBoolean());
        }
        JsonObject json = element.getAsJsonObject();
        long kinds = List.of("all", "any", "not", "completed", "variable", "function", "item", "tag").stream()
                .filter(json::has)
                .count();
        if (kinds != 1) {
            throw new IllegalArgumentException("Each story condition must specify exactly one kind");
        }
        if (json.has("all") || json.has("any")) {
            boolean all = json.has("all");
            JsonArray array = json.getAsJsonArray(all ? "all" : "any");
            if (array.isEmpty() || array.size() > 32) {
                throw new IllegalArgumentException("Condition group must contain 1-32 children");
            }
            return new Group(
                    all,
                    array.asList().stream()
                            .map(child -> parse(child, depth + 1))
                            .toList());
        }
        if (json.has("not")) {
            return new Not(parse(json.get("not"), depth + 1));
        }
        if (json.has("completed")) {
            return new Completed(json.get("completed").getAsString());
        }
        if (json.has("variable")) {
            return parseVariable(json);
        }
        if (json.has("function")) {
            return parseFunction(json);
        }
        boolean tag = json.has("tag");
        String id = json.get(tag ? "tag" : "item").getAsString();
        int count = json.has("count") ? json.get("count").getAsInt() : 1;
        if (!id.matches("[a-z0-9_.-]+:[a-z0-9/._-]+") || count < 1 || count > 9999) {
            throw new IllegalArgumentException("Invalid item condition id: " + id);
        }
        String key = (tag ? "tag|" : "item|") + id + "|" + count;
        if (key.length() > 160) {
            throw new IllegalArgumentException("Item condition key is too long");
        }
        return new Inventory(key);
    }

    private static Condition parseVariable(JsonObject json) {
        String operator = parseOperator(json, "Variable");
        Object expected = parseExpected(json, operator);
        return new Variable(json.get("variable").getAsString(), operator, expected);
    }

    private static Condition parseFunction(JsonObject json) {
        String operator = parseOperator(json, "Function");
        Object expected = parseExpected(json, operator);
        List<Object> args = new ArrayList<>();
        if (json.has("args")) {
            JsonArray rawArgs = json.getAsJsonArray("args");
            for (JsonElement rawArg : rawArgs) {
                args.add(StoryValue.fromJson(rawArg));
            }
        }
        return new Function(new StoryFunctionCall(json.get("function").getAsString(), args), operator, expected);
    }

    private static String parseOperator(JsonObject json, String label) {
        List<String> operators = List.of("equals", "at_least", "at_most").stream()
                .filter(json::has)
                .toList();
        if (operators.size() != 1) {
            throw new IllegalArgumentException(label + " condition must specify equals, at_least or at_most");
        }
        return operators.get(0);
    }

    private static Object parseExpected(JsonObject json, String operator) {
        JsonPrimitive value = json.getAsJsonPrimitive(operator);
        Object expected =
                value.isBoolean() ? value.getAsBoolean() : value.isNumber() ? value.getAsDouble() : value.getAsString();
        if (!operator.equals("equals") && !(expected instanceof Number)) {
            throw new IllegalArgumentException("Range conditions only support numeric values");
        }
        return expected;
    }
}
