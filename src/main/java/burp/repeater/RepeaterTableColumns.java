package burp.repeater;

import java.util.Arrays;

enum RepeaterTableColumns {

    ID("#", 5, Integer.class),
    SOURCE("Source", 8, String.class),
    METHOD("Method", 7, String.class),
    URL("URL", 22, String.class),
    STATUS("Status", 7, Integer.class),
    LENGTH("Length", 7, Integer.class),
    CONTENT_LENGTH("Content-Length", 7, Integer.class),
    TIME_MS("Time (ms)", 7, Long.class),
    NOTES("Notes", 22, String.class),
    TIMESTAMP("Time", 15, String.class);

    private final String header;
    private final int widthPercentage;
    private final Class<?> type;

    RepeaterTableColumns(String header, int widthPercentage, Class<?> type) {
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
