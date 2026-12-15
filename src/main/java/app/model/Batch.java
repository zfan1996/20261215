package app.model;

import java.util.*;

public final class Batch {
    public final long id;
    public final String filename;
    public final long uploadedAt;
    public final int total;
    public final int validCount;

    public Batch(long id, String filename, long uploadedAt, int total, int validCount) {
        this.id = id;
        this.filename = filename;
        this.uploadedAt = uploadedAt;
        this.total = total;
        this.validCount = validCount;
    }

    public int invalidCount() {
        return total - validCount;
    }
}
