package edu.sit.tutoring.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * The quoting rules are the contract between the writer and the reader, so both directions
 * are pinned here: what a line looks like, and what comes back out of it.
 */
class CsvUtilTest {

    @Test
    void plainFieldsAreWrittenWithoutQuotes() {
        assertEquals("Amina Yusuf,amina,CS102",
                CsvUtil.formatLine(List.of("Amina Yusuf", "amina", "CS102")));
    }

    @Test
    void fieldsContainingCommasAreQuoted() {
        assertEquals("\"Library, Level 3\",6",
                CsvUtil.formatLine(List.of("Library, Level 3", "6")));
    }

    @Test
    void quotesAreDoubledInsideQuotedFields() {
        assertEquals("\"He said \"\"hello\"\"\",x",
                CsvUtil.formatLine(List.of("He said \"hello\"", "x")));
    }

    @Test
    void lineBreaksBecomeSpacesSoOneRecordStaysOneLine() {
        String line = CsvUtil.formatLine(List.of("first\nsecond\r\nthird", "x"));

        assertEquals("first second third,x", line);
        assertFalse(line.contains("\n"));
    }

    @Test
    void nullFieldIsWrittenAsEmpty() {
        assertEquals("a,,c", CsvUtil.formatLine(Arrays.asList("a", null, "c")));
    }

    @Test
    void parsingUndoesQuoting() {
        List<String> fields = List.of("Yusuf, Amina", "He said \"hi\"", "MATH101");

        assertEquals(fields, CsvUtil.parseLine(CsvUtil.formatLine(fields)));
    }

    @Test
    void emptyFieldsSurviveTheRoundTrip() {
        List<String> fields = List.of("", "b", "");

        assertEquals(fields, CsvUtil.parseLine(CsvUtil.formatLine(fields)));
    }

    @Test
    void trailingEmptyFieldIsKept() {
        assertEquals(List.of("a", "b", ""), CsvUtil.parseLine("a,b,"));
    }

    @Test
    void blankLineIsOneEmptyField() {
        assertEquals(List.of(""), CsvUtil.parseLine(""));
    }

    @Test
    void strayQuoteInsideAFieldIsReadAsTextNotAsAnError() {
        assertEquals(List.of("5\" screen"), CsvUtil.parseLine("5\" screen"));
    }
}
