package burp.issues;

import java.util.Arrays;

enum IssueTableColumns {

    ID("#", 5, Integer.class),
    NAME("Name", 30, String.class),
    SEVERITY("Severity", 5, String.class),
    CONFIDENCE("Confidence", 5, String.class),
    HOST("Host", 30, String.class),
    PATH("Path", 25, String.class);

    private final String header;
    private final int widthPercentage;
    private final Class<?> type;

    IssueTableColumns(String header, int widthPercentage, Class<?> type) {
        this.header = header;
        this.widthPercentage = widthPercentage;
        this.type = type;
    }

    static int[] columnWidthPercentages() {
        return Arrays.stream(values()).mapToInt(c -> c.widthPercentage).toArray();
    }

    static String headerWithIndex(int index) {
        return values()[index].header;
    }

    static Class<?> typeForIndex(int index) {
        return values()[index].type;
    }

    static int count() {
        return values().length;
    }
}
