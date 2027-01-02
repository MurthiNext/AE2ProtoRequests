package com.murthinext.ae2pr.story.dsl.validate;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

public final class ValidationReport {

    private final List<DslDiagnostic> diagnostics = new ArrayList<>();

    public void add(DslDiagnostic diagnostic) {
        diagnostics.add(diagnostic);
    }

    public void addAll(Collection<DslDiagnostic> items) {
        diagnostics.addAll(items);
    }

    public void addAll(ValidationReport other) {
        diagnostics.addAll(other.diagnostics);
    }

    public void error(String scope, String tag, String message) {
        add(DslDiagnostic.error(scope, tag, message));
    }

    public void warning(String scope, String tag, String message) {
        add(DslDiagnostic.warning(scope, tag, message));
    }

    public List<DslDiagnostic> diagnostics() {
        return Collections.unmodifiableList(new ArrayList<>(diagnostics));
    }

    public List<DslDiagnostic> errors() {
        return diagnostics.stream()
                .filter(diagnostic -> diagnostic.severity() == DslDiagnostic.Severity.ERROR)
                .toList();
    }

    public List<DslDiagnostic> warnings() {
        return diagnostics.stream()
                .filter(diagnostic -> diagnostic.severity() == DslDiagnostic.Severity.WARNING)
                .toList();
    }

    public boolean hasErrors() {
        return diagnostics.stream().anyMatch(diagnostic -> diagnostic.severity() == DslDiagnostic.Severity.ERROR);
    }

    public List<String> formatted() {
        return diagnostics.stream().map(DslDiagnostic::format).toList();
    }
}
