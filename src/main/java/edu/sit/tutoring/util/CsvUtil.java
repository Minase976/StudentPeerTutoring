package edu.sit.tutoring.util;

import java.util.ArrayList;
import java.util.List;

/**
 * The two text operations the store needs: a row of values → one CSV line, and one line →
 * the row it came from.
 *
 * <p>It is pure text, on purpose. No {@code Path}, no stream, no {@code DataManager}: that
 * way the quoting rules can be tested exhaustively in microseconds, and the only class
 * that has to be careful about files is the data layer.
 *
 * <p>Quoting follows the usual convention: a field is wrapped in {@code "} only when it
 * contains a comma or a quote, and inner quotes are doubled. Quoting every field would
 * also work, but it makes the file unreadable in a text editor — and being readable is
 * half the reason CSV was chosen over serialised objects (A10).
 */
public final class CsvUtil {

    private static final char DELIMITER = ',';
    private static final char QUOTE = '"';

    private CsvUtil() {
    }

    /**
     * Turns one record into a single line, without a trailing newline.
     *
     * <p>Line breaks inside a value become a space before quoting. A quoted field is
     * allowed to contain a newline by the CSV convention, but then one record spans two
     * lines and every hand-check of the file ("is this row complete?") gets harder for a
     * first-year team. A request message has no use for a paragraph break that survives a
     * restart, so nothing is lost (blueprint 4).
     *
     * @param fields the values in column order; {@code null} is written as an empty field
     */
    public static String formatLine(List<String> fields) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) {
                line.append(DELIMITER);
            }
            line.append(escape(fields.get(i)));
        }
        return line.toString();
    }

    /**
     * Splits one line into its fields, undoing {@link #formatLine(List)}.
     *
     * <p>It is deliberately forgiving: an unterminated quote or a stray quote mid-field is
     * read as literal text instead of throwing. The caller rejects a row with the wrong
     * number of columns and skips it (blueprint 4, load strategy), so a malformed line has
     * to produce a row the caller can reject — not an exception that aborts the load.
     *
     * <p>An empty line yields one empty field, which is how the caller tells a blank row
     * apart from a row of empty values.
     */
    public static List<String> parseLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean insideQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char current = line.charAt(i);
            if (insideQuotes) {
                if (current != QUOTE) {
                    field.append(current);
                } else if (i + 1 < line.length() && line.charAt(i + 1) == QUOTE) {
                    // "" inside a quoted field is one literal quote.
                    field.append(QUOTE);
                    i++;
                } else {
                    insideQuotes = false;
                }
            } else if (current == QUOTE) {
                // A quote only opens a quoted field at the start of the field; `5" screen`
                // is a size, not a broken record.
                if (field.isEmpty()) {
                    insideQuotes = true;
                } else {
                    field.append(QUOTE);
                }
            } else if (current == DELIMITER) {
                fields.add(field.toString());
                field.setLength(0);
            } else {
                field.append(current);
            }
        }

        fields.add(field.toString());
        return fields;
    }

    private static String escape(String value) {
        String field = value == null ? "" : value;
        field = field.replace("\r\n", " ")
                .replace('\r', ' ')
                .replace('\n', ' ');

        boolean needsQuotes = field.indexOf(DELIMITER) >= 0 || field.indexOf(QUOTE) >= 0;
        if (!needsQuotes) {
            return field;
        }
        return QUOTE + field.replace("\"", "\"\"") + QUOTE;
    }
}
