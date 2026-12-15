package app.model;

import java.util.*;

public final class CheckedRow {
    public final int number;
    public final String name;
    public final String email;
    public final String department;
    public final List<String> errors;

    public CheckedRow(int number, String name, String email, String department, List<String> errors) {
        this.number = number;
        this.name = name;
        this.email = email;
        this.department = department;
        this.errors = Collections.unmodifiableList(new ArrayList<>(errors));
    }

    public boolean valid() {
        return errors.isEmpty();
    }
}
