package com.tsi.kidsmed.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the medicines in text that was read from a prescription (by OCR, or pasted).
 *
 * It only copies what the text says. It never adds a medicine, a dose or a duration, and a
 * field it cannot find stays empty. The user always checks the result before it is saved.
 */
public final class PrescriptionParser {

    /** How often the text says to take the medicine, in times per day, or a special case. */
    public static final int FREQ_UNKNOWN = 0;
    public static final int FREQ_BEDTIME = -1;
    public static final int FREQ_AS_NEEDED = -2;

    public static final int FOOD_NONE = 0;
    public static final int FOOD_AFTER = 1;
    public static final int FOOD_BEFORE = 2;
    public static final int FOOD_WITH = 3;

    /** One medicine found in the text. Empty strings and zeros mean "not found". */
    public static final class Item {
        /** Name with its strength, for example "Paracetamol 500 mg". */
        public String name = "";
        /** One of the types in the medicine form: Tablet, Syrup, Drops, Injection, Other. */
        public String type = "";
        /** How much per intake exactly as written, for example "1 tablet" or "5 ml". */
        public String dose = "";
        /** Times per day (1 to 6) or FREQ_BEDTIME / FREQ_AS_NEEDED; FREQ_UNKNOWN if absent. */
        public int timesPerDay = FREQ_UNKNOWN;
        public int food = FOOD_NONE;
        /** Whole days, or 0 when no duration is written. */
        public int days = 0;
        /** The text this item was read from, so the user can recognise it. */
        public String source = "";
    }

    private PrescriptionParser() { }

    private static final Pattern FORM = Pattern.compile(
            "^(t(?=\\.)|tab(?:let)?s?|cap(?:sule)?s?|syp|syr(?:up)?|susp(?:ension)?|inj(?:ection)?|"
                    + "drops?|gtt|oint(?:ment)?|cream|gel|lotion|neb)\\b\\.?\\s*",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern NUMBERING = Pattern.compile(
            "^\\s*(?:\\(?\\d{1,2}\\s*[.)]|[-\\u2022*>]|rx\\.?)\\s*", Pattern.CASE_INSENSITIVE);
    private static final Pattern CONTINUATION = Pattern.compile(
            "^(?:[0-9OolI]\\s*[-\\u2013\\u2014]|x\\s*\\d|\\u00d7|\\d+\\s*(?:days?|ml|tab)|"
                    + "(?:od|bd|bid|tds|tid|qid|hs|sos|prn|once|twice|thrice|daily|every|after|"
                    + "before|with|for|take|apply|morning|night|at)\\b)", Pattern.CASE_INSENSITIVE);
    private static final Pattern STRENGTH = Pattern.compile(
            "(\\d+(?:[.,]\\d+)?)\\s*(mg|mcg|\\u00b5g|g|ml|iu|units?)"
                    + "(?:\\s*/\\s*(\\d+(?:[.,]\\d+)?)\\s*(mg|g|ml))?\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern INTAKE = Pattern.compile(
            "(?:(?<!\\d)(\\d+(?:/\\d+)?)|\\b(one|two)\\b|(\\u00bd))\\s*(tab(?:let)?s?|cap(?:sule)?s?|tsp|"
                    + "teaspoons?|ml|drops?|puffs?)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern PATTERN_DAILY = Pattern.compile(
            "(?<![\\w])([0-9OolI])\\s*[-\\u2013\\u2014]\\s*([0-9OolI])\\s*[-\\u2013\\u2014]\\s*"
                    + "([0-9OolI])(?:\\s*[-\\u2013\\u2014]\\s*([0-9OolI]))?(?![\\w])");
    private static final Pattern EVERY_HOURS = Pattern.compile(
            "(?:every|q)\\s*(\\d{1,2})\\s*(?:hours?|hrs?|h)\\b|\\b(\\d{1,2})\\s*hourly",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern DAYS_A = Pattern.compile(
            "(?:x|\\u00d7|for)\\s*(\\d{1,3})\\s*(?:days?|d)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern DAYS_B = Pattern.compile(
            "\\b(\\d{1,3})\\s*days?\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern WEEKS = Pattern.compile(
            "\\b(\\d{1,2})\\s*(?:weeks?|wks?)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern MONTHS = Pattern.compile(
            "\\b(\\d{1,2})\\s*months?\\b", Pattern.CASE_INSENSITIVE);

    /** The medicines found in the text, in the order they appear. Never null. */
    public static List<Item> parse(String text) {
        List<Item> items = new ArrayList<Item>();
        if (text == null) {
            return items;
        }
        String[] lines = text.replace('\r', '\n').split("\n");
        int i = 0;
        while (i < lines.length) {
            String line = clean(lines[i]);
            if (!isMedicineLine(line)) {
                i++;
                continue;
            }
            StringBuilder block = new StringBuilder(line);
            int j = i + 1;
            // Following lines belong to this medicine until the next medicine or a blank line.
            while (j < lines.length && j - i <= 2) {
                String next = clean(lines[j]);
                if (next.isEmpty() || isMedicineLine(next) || !continues(next)) {
                    break;
                }
                block.append(' ').append(next);
                j++;
            }
            Item item = read(line, block.toString());
            if (item != null) {
                items.add(item);
            }
            i = j;
        }
        return items;
    }

    private static String clean(String line) {
        // OCR often reads "ml" as "mi" after a number.
        return line.replace('\t', ' ').replaceAll("\\s+", " ")
                .replaceAll("(?i)(\\d)\\s*mi\\b", "$1 ml").trim();
    }

    /** A line under a medicine belongs to it only if it starts like a schedule, not like a note. */
    private static boolean continues(String line) {
        return CONTINUATION.matcher(line).find();
    }

    private static String stripNumbering(String line) {
        return NUMBERING.matcher(line).replaceFirst("").trim();
    }

    private static boolean isMedicineLine(String line) {
        String body = stripNumbering(line);
        if (body.length() < 3) {
            return false;
        }
        if (FORM.matcher(body).find()) {
            return true;
        }
        return STRENGTH.matcher(body).find()
                && (PATTERN_DAILY.matcher(body).find() || DAYS_A.matcher(body).find()
                || frequency(body) != FREQ_UNKNOWN);
    }

    private static Item read(String firstLine, String block) {
        String body = stripNumbering(firstLine);
        Item item = new Item();
        item.source = block;
        Matcher form = FORM.matcher(body);
        String formWord = "";
        if (form.find()) {
            formWord = form.group(1).toLowerCase(Locale.ENGLISH);
            body = body.substring(form.end());
        }
        item.type = typeOf(formWord);
        // The name is the words before the strength, a number, a dash or a bracket.
        Matcher strength = STRENGTH.matcher(body);
        String strengthText = "";
        String rawStrength = "";
        int nameEnd = body.length();
        if (strength.find()) {
            nameEnd = strength.start();
            boolean volumeOnly = strength.group(2).equalsIgnoreCase("ml")
                    && strength.group(3) == null;
            // "Syp. Cough Relief 5 ml" gives the amount to take, not a strength of the medicine.
            if (!volumeOnly) {
                rawStrength = strength.group();
                strengthText = tidyStrength(rawStrength);
            }
        }
        String name = firstWords(body.substring(0, nameEnd));
        if (name.length() < 2) {
            return null;
        }
        item.name = niceCase(name) + (strengthText.isEmpty() ? "" : " " + strengthText);
        if (item.type.isEmpty()) {
            item.type = "Other";
        }
        // The strength is removed first, so "5 ml" in "125 mg/5 ml" is not read as the dose.
        String rest = block;
        if (!rawStrength.isEmpty() && block.contains(rawStrength)) {
            int at = block.indexOf(rawStrength);
            rest = block.substring(0, at) + " " + block.substring(at + rawStrength.length());
        }
        item.dose = intake(rest, item.type);
        item.timesPerDay = frequency(block);
        item.food = food(block);
        item.days = days(block);
        if (item.timesPerDay == FREQ_UNKNOWN && item.days == 0 && item.dose.isEmpty()
                && item.food == FOOD_NONE && strengthText.isEmpty()) {
            return null;
        }
        // The 1-0-1 style pattern also tells how many tablets each time, when all are the same.
        String perTime = patternQuantity(block);
        if (item.dose.isEmpty() && !perTime.isEmpty() && "Tablet".equals(item.type)) {
            String unit = formWord.startsWith("cap") ? "capsule" : "tablet";
            item.dose = perTime + " " + unit + (perTime.equals("1") ? "" : "s");
        }
        return item;
    }

    private static String typeOf(String formWord) {
        if (formWord.startsWith("tab") || formWord.startsWith("cap") || formWord.equals("t")) {
            return "Tablet";
        }
        if (formWord.startsWith("syp") || formWord.startsWith("syr")
                || formWord.startsWith("susp")) {
            return "Syrup";
        }
        if (formWord.startsWith("drop") || formWord.equals("gtt")) {
            return "Drops";
        }
        if (formWord.startsWith("inj")) {
            return "Injection";
        }
        return formWord.isEmpty() ? "" : "Other";
    }

    private static String tidyStrength(String raw) {
        return raw.toLowerCase(Locale.ENGLISH).replaceAll("\\s*/\\s*", "/")
                .replaceAll("(\\d)\\s*([a-z\\u00b5])", "$1 $2").replace(',', '.')
                .replaceAll("\\biu\\b", "IU");
    }

    /**
     * The leading words of a name: letters, digits inside a word, hyphens and plus signs. A bare
     * number of 2 to 4 digits right after the name is kept, because brands use it ("Azithral 500").
     */
    private static String firstWords(String text) {
        String[] words = text.split(" ");
        StringBuilder name = new StringBuilder();
        boolean tookNumber = false;
        for (int k = 0; k < words.length; k++) {
            String word = words[k];
            if (!word.isEmpty() && Character.isDigit(word.charAt(0))) {
                String next = k + 1 < words.length ? words[k + 1].toLowerCase(Locale.ENGLISH) : "";
                boolean brandNumber = name.length() > 0 && !tookNumber
                        && word.matches("\\d{2,4}")
                        && !next.matches("(days?|d|ml|mg|mcg|g|iu|tab.*|cap.*|tsp|drops?|puffs?)\\.?");
                if (!brandNumber) {
                    break;
                }
                tookNumber = true;
                name.append(" ").append(word);
                continue;
            }
            String w = word.replaceAll("^[^A-Za-z\\u0B80-\\u0BFF]+|[^A-Za-z0-9\\u0B80-\\u0BFF+]+$",
                    "");
            if (w.isEmpty() || !Character.isLetter(w.charAt(0)) || isScheduleWord(w)) {
                break;
            }
            name.append(name.length() == 0 ? "" : " ").append(w);
            if (word.endsWith(",") || word.endsWith("-") || word.endsWith("(")) {
                break;
            }
        }
        return name.toString().trim();
    }

    private static boolean isScheduleWord(String w) {
        String l = w.toLowerCase(Locale.ENGLISH);
        return l.equals("od") || l.equals("bd") || l.equals("tds") || l.equals("qid")
                || l.equals("sos") || l.equals("prn") || l.equals("x") || l.equals("for")
                || l.equals("after") || l.equals("before") || l.equals("once")
                || l.equals("twice") || l.equals("daily") || l.equals("every");
    }

    /** Keeps normal capitalisation, but turns an all-capitals word (typical of OCR) into Word. */
    private static String niceCase(String name) {
        StringBuilder out = new StringBuilder();
        for (String word : name.split(" ")) {
            boolean upper = word.length() > 3 && word.equals(word.toUpperCase(Locale.ENGLISH));
            String w = upper ? word.charAt(0) + word.substring(1).toLowerCase(Locale.ENGLISH)
                    : word;
            out.append(out.length() == 0 ? "" : " ").append(w);
        }
        return out.toString();
    }

    private static String intake(String text, String type) {
        Matcher m = INTAKE.matcher(text);
        while (m.find()) {
            String amount = m.group(1) != null ? m.group(1)
                    : m.group(2) != null ? m.group(2).toLowerCase(Locale.ENGLISH) : "1/2";
            String unit = m.group(4).toLowerCase(Locale.ENGLISH);
            if (amount.equals("one")) {
                amount = "1";
            } else if (amount.equals("two")) {
                amount = "2";
            }
            if (unit.startsWith("tab")) {
                unit = amount.equals("1") ? "tablet" : "tablets";
            } else if (unit.startsWith("cap")) {
                unit = amount.equals("1") ? "capsule" : "capsules";
            } else if (unit.startsWith("teaspoon") || unit.equals("tsp")) {
                unit = "tsp";
            } else if (unit.startsWith("drop")) {
                unit = amount.equals("1") ? "drop" : "drops";
            } else if (unit.startsWith("puff")) {
                unit = amount.equals("1") ? "puff" : "puffs";
            }
            return amount + " " + unit;
        }
        return "";
    }

    private static int digit(char c) {
        if (c == 'O' || c == 'o') {
            return 0;
        }
        if (c == 'l' || c == 'I') {
            return 1;
        }
        return c - '0';
    }

    private static int[] dailyPattern(String text) {
        Matcher m = PATTERN_DAILY.matcher(text);
        if (!m.find()) {
            return null;
        }
        int n = m.group(4) == null ? 3 : 4;
        int[] values = new int[n];
        for (int k = 0; k < n; k++) {
            values[k] = digit(m.group(k + 1).charAt(0));
        }
        return values;
    }

    private static String patternQuantity(String text) {
        int[] values = dailyPattern(text);
        if (values == null) {
            return "";
        }
        int quantity = 0;
        for (int v : values) {
            if (v > 0) {
                if (quantity != 0 && quantity != v) {
                    return "";
                }
                quantity = v;
            }
        }
        return quantity == 0 ? "" : String.valueOf(quantity);
    }

    static int frequency(String text) {
        int[] values = dailyPattern(text);
        if (values != null) {
            int times = 0;
            for (int v : values) {
                if (v > 0) {
                    times++;
                }
            }
            if (times > 0) {
                return times;
            }
        }
        String t = " " + text.toLowerCase(Locale.ENGLISH) + " ";
        if (has(t, "\\b(sos|prn)\\b|if needed|when required|as needed|when needed")) {
            return FREQ_AS_NEEDED;
        }
        if (has(t, "\\bqid\\b|\\bqds\\b|four times|4 times|4x|4 x")) {
            return 4;
        }
        if (has(t, "\\btds\\b|\\btid\\b|thrice|three times|3 times|3x|3 x")) {
            return 3;
        }
        if (has(t, "\\bbd\\b|\\bbid\\b|\\bbds\\b|twice|two times|2 times|2x|2 x")) {
            return 2;
        }
        if (has(t, "\\bod\\b|\\bqd\\b|once|1 time|1x|1 x|daily")) {
            return 1;
        }
        if (has(t, "\\bhs\\b|bed ?time|at night")) {
            return FREQ_BEDTIME;
        }
        Matcher h = EVERY_HOURS.matcher(text);
        if (h.find()) {
            int hours = Integer.parseInt(h.group(1) != null ? h.group(1) : h.group(2));
            if (hours > 0 && 24 % hours == 0) {
                return 24 / hours;
            }
        }
        return FREQ_UNKNOWN;
    }

    private static boolean has(String text, String regex) {
        return Pattern.compile(regex).matcher(text).find();
    }

    static int food(String text) {
        String t = " " + text.toLowerCase(Locale.ENGLISH) + " ";
        if (has(t, "before (food|meals?|eating|breakfast)|\\bac\\b|\\bbf\\b|empty stomach")) {
            return FOOD_BEFORE;
        }
        if (has(t, "after (food|meals?|eating|breakfast|lunch|dinner)|\\bpc\\b|\\baf\\b")) {
            return FOOD_AFTER;
        }
        if (has(t, "with (food|milk|meals?)")) {
            return FOOD_WITH;
        }
        return FOOD_NONE;
    }

    static int days(String text) {
        int value = 0;
        Matcher m = DAYS_A.matcher(text);
        if (m.find()) {
            value = Integer.parseInt(m.group(1));
        } else if ((m = DAYS_B.matcher(text)).find()) {
            value = Integer.parseInt(m.group(1));
        } else if ((m = WEEKS.matcher(text)).find()) {
            value = Integer.parseInt(m.group(1)) * 7;
        } else if ((m = MONTHS.matcher(text)).find()) {
            value = Integer.parseInt(m.group(1)) * 30;
        }
        return value > 0 && value <= 3650 ? value : 0;
    }
}
