package com.murthinext.ae2pr.story.dsl.validate;

public record DslDiagnostic(Severity severity, String scope, String tag, String message) {

    public enum Severity {
        ERROR,
        WARNING
    }

    public static DslDiagnostic error(String scope, String tag, String message) {
        return new DslDiagnostic(Severity.ERROR, scope, tag, message);
    }

    public static DslDiagnostic warning(String scope, String tag, String message) {
        return new DslDiagnostic(Severity.WARNING, scope, tag, message);
    }

    public String format() {
        StringBuilder builder = new StringBuilder();
        builder.append('[').append(severity).append("] ");
        if (scope != null && !scope.isBlank()) {
            builder.append(scope);
        }
        if (tag != null && !tag.isBlank()) {
            builder.append(" # ").append(tag.strip());
        }
        builder.append(": ").append(message);
        return builder.toString();
    }
}
