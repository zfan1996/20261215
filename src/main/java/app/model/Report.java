package app.model;

import java.util.*;

public final class Report {
    public final Batch batch;
    public final List<CheckedRow> rows;

    public Report(Batch batch, List<CheckedRow> rows) {
        this.batch = batch;
        this.rows = Collections.unmodifiableList(new ArrayList<>(rows));
    }
}
